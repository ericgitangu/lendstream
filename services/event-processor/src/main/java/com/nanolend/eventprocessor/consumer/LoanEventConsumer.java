package com.nanolend.eventprocessor.consumer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nanolend.eventprocessor.domain.EventLog;
import com.nanolend.eventprocessor.domain.LoanEvent;
import com.nanolend.eventprocessor.handler.EventHandler;
import com.nanolend.eventprocessor.handler.EventHandlerRegistry;
import com.nanolend.eventprocessor.producer.DlqProducer;
import com.nanolend.eventprocessor.repository.EventLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "nanolend.consumer-mode", havingValue = "kafka", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class LoanEventConsumer {

    private final ObjectMapper objectMapper;
    private final EventLogRepository eventLogRepository;
    private final EventHandlerRegistry eventHandlerRegistry;
    private final DlqProducer dlqProducer;

    @KafkaListener(topics = "loan-events", groupId = "event-processor")
    public void handle(ConsumerRecord<String, String> record, Acknowledgment ack) {
        String correlationId = extractCorrelationId(record);

        try {
            MDC.put("correlationId", correlationId);
            MDC.put("service", "event-processor");

            log.info("Received event from topic={}, partition={}, offset={}, key={}",
                    record.topic(), record.partition(), record.offset(), record.key());

            LoanEvent event = deserializeEvent(record.value());
            if (event == null) {
                log.error("Failed to deserialize event, sending to DLQ: key={}", record.key());
                dlqProducer.sendToDlq(record.key(), record.value(),
                        "Deserialization failed", correlationId);
                ack.acknowledge();
                return;
            }

            MDC.put("eventType", event.getEventType());

            // Set correlation ID on event if not already present
            if (event.getCorrelationId() == null) {
                event.setCorrelationId(correlationId);
            }

            if (eventLogRepository.existsByEventId(event.getId())) {
                log.info("Duplicate event detected, skipping: eventId={}, loanId={}",
                        event.getId(), event.getLoanId());
                ack.acknowledge();
                return;
            }

            EventHandler handler = eventHandlerRegistry.getHandler(event.getEventType());
            if (handler == null) {
                log.warn("No handler registered for eventType={}, sending to DLQ", event.getEventType());
                dlqProducer.sendToDlq(record.key(), record.value(),
                        "No handler for eventType: " + event.getEventType(), correlationId);
                ack.acknowledge();
                return;
            }

            handler.handle(event);

            EventLog eventLog = EventLog.builder()
                    .eventId(event.getId())
                    .aggregateId(String.valueOf(event.getLoanId()))
                    .eventType(event.getEventType())
                    .payload(record.value())
                    .processedAt(Instant.now())
                    .build();
            eventLogRepository.save(eventLog);

            log.info("Event processed and logged: eventId={}, eventType={}, loanId={}",
                    event.getId(), event.getEventType(), event.getLoanId());

            ack.acknowledge();

        } catch (Exception e) {
            log.error("Error processing event: key={}, error={}", record.key(), e.getMessage(), e);

            // Send to DLQ on exception
            dlqProducer.sendToDlq(record.key(), record.value(),
                    e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName(),
                    correlationId);

            // Acknowledge the original message so we don't re-process it endlessly
            ack.acknowledge();
        } finally {
            MDC.clear();
        }
    }

    private LoanEvent deserializeEvent(String json) {
        try {
            return objectMapper.readValue(json, LoanEvent.class);
        } catch (JsonProcessingException e) {
            log.error("JSON deserialization failed: {}", e.getMessage());
            return null;
        }
    }

    private String extractCorrelationId(ConsumerRecord<String, String> record) {
        Header header = record.headers().lastHeader("X-Correlation-ID");
        if (header != null) {
            return new String(header.value(), StandardCharsets.UTF_8);
        }
        return UUID.randomUUID().toString();
    }
}
