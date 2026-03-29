package com.nanolend.eventprocessor.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nanolend.eventprocessor.domain.EventLog;
import com.nanolend.eventprocessor.domain.LoanEvent;
import com.nanolend.eventprocessor.handler.EventHandler;
import com.nanolend.eventprocessor.handler.EventHandlerRegistry;
import com.nanolend.eventprocessor.producer.DlqProducer;
import com.nanolend.eventprocessor.repository.EventLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/internal/events")
@ConditionalOnProperty(name = "nanolend.consumer-mode", havingValue = "http-push")
@RequiredArgsConstructor
@Slf4j
public class EventPushController {

    private final ObjectMapper objectMapper;
    private final EventLogRepository eventLogRepository;
    private final EventHandlerRegistry eventHandlerRegistry;
    private final DlqProducer dlqProducer;

    @org.springframework.beans.factory.annotation.Value("${nanolend.qstash.signing-key:}")
    private String qstashSigningKey;

    @PostMapping
    public ResponseEntity<Map<String, String>> handleEvent(
            @RequestBody String body,
            @RequestHeader(value = "Upstash-Signature", required = false) String signature) {

        String correlationId = UUID.randomUUID().toString();

        try {
            MDC.put("correlationId", correlationId);
            MDC.put("service", "event-processor");

            if (!verifySignature(body, signature)) {
                log.warn("Invalid QStash signature, rejecting event");
                return ResponseEntity.status(401)
                        .body(Map.of("error", "Invalid signature"));
            }

            LoanEvent event = objectMapper.readValue(body, LoanEvent.class);
            if (event == null) {
                log.error("Failed to deserialize event from HTTP push");
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Invalid event payload"));
            }

            MDC.put("eventType", event.getEventType());

            if (event.getCorrelationId() == null) {
                event.setCorrelationId(correlationId);
            }

            // Idempotency check
            if (eventLogRepository.existsByEventId(event.getId())) {
                log.info("Duplicate event detected, skipping: eventId={}", event.getId());
                return ResponseEntity.ok(Map.of("status", "duplicate"));
            }

            // Route to handler
            EventHandler handler = eventHandlerRegistry.getHandler(event.getEventType());
            if (handler == null) {
                log.warn("No handler for eventType={}", event.getEventType());
                dlqProducer.sendToDlq(String.valueOf(event.getLoanId()), body,
                        "No handler for eventType: " + event.getEventType(), correlationId);
                return ResponseEntity.ok(Map.of("status", "no_handler"));
            }

            handler.handle(event);

            // Save to event_log
            EventLog eventLog = EventLog.builder()
                    .eventId(event.getId())
                    .aggregateId(String.valueOf(event.getLoanId()))
                    .eventType(event.getEventType())
                    .payload(body)
                    .processedAt(Instant.now())
                    .build();
            eventLogRepository.save(eventLog);

            log.info("Event processed via HTTP push: eventId={}, eventType={}, loanId={}",
                    event.getId(), event.getEventType(), event.getLoanId());

            return ResponseEntity.ok(Map.of("status", "processed"));

        } catch (Exception e) {
            log.error("Error processing HTTP push event: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage() != null ? e.getMessage() : "Internal error"));
        } finally {
            MDC.clear();
        }
    }

    private boolean verifySignature(String body, String signature) {
        if (qstashSigningKey == null || qstashSigningKey.isBlank()) {
            return true; // Skip verification if no key configured
        }
        if (signature == null || signature.isBlank()) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(qstashSigningKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String expected = Base64.getEncoder().encodeToString(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
            return expected.equals(signature);
        } catch (Exception e) {
            log.error("Signature verification failed: {}", e.getMessage());
            return false;
        }
    }
}
