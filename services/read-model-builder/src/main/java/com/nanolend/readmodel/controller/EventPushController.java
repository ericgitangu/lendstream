package com.nanolend.readmodel.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nanolend.readmodel.domain.LoanEvent;
import com.nanolend.readmodel.projection.Customer360Projection;
import com.nanolend.readmodel.projection.DailyStatsProjection;
import com.nanolend.readmodel.projection.EventHistoryProjection;
import com.nanolend.readmodel.projection.LoanSummaryProjection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

@RestController
@RequestMapping("/internal/events")
@ConditionalOnProperty(name = "nanolend.consumer-mode", havingValue = "http-push")
@RequiredArgsConstructor
@Slf4j
public class EventPushController {

    private final ObjectMapper objectMapper;
    private final LoanSummaryProjection loanSummaryProjection;
    private final DailyStatsProjection dailyStatsProjection;
    private final Customer360Projection customer360Projection;
    private final EventHistoryProjection eventHistoryProjection;

    @org.springframework.beans.factory.annotation.Value("${nanolend.qstash.signing-key:}")
    private String qstashSigningKey;

    @PostMapping
    public ResponseEntity<Map<String, String>> handleEvent(
            @RequestBody String body,
            @RequestHeader(value = "Upstash-Signature", required = false) String signature) {

        try {
            if (!verifySignature(body, signature)) {
                log.warn("Invalid QStash signature, rejecting event");
                return ResponseEntity.status(401)
                        .body(Map.of("error", "Invalid signature"));
            }

            LoanEvent event = objectMapper.readValue(body, LoanEvent.class);

            if (event.getCorrelationId() != null) {
                MDC.put("correlationId", event.getCorrelationId());
            }

            log.info("Received event via HTTP push: type={}, loanId={}, customer={}",
                    event.getEventType(), event.getLoanId(), event.getCustomerNumber());

            loanSummaryProjection.handle(event);
            dailyStatsProjection.handle(event);
            customer360Projection.handle(event);
            eventHistoryProjection.handle(event);

            log.debug("Successfully processed HTTP push event: {}", event.getId());

            return ResponseEntity.ok(Map.of("status", "processed"));

        } catch (Exception e) {
            log.error("Failed to process HTTP push event: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage() != null ? e.getMessage() : "Internal error"));
        } finally {
            MDC.remove("correlationId");
        }
    }

    private boolean verifySignature(String body, String signature) {
        if (qstashSigningKey == null || qstashSigningKey.isBlank()) {
            return true;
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
