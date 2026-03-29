package com.nanolend.readmodel.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nanolend.readmodel.domain.LoanEvent;
import com.nanolend.readmodel.projection.Customer360Projection;
import com.nanolend.readmodel.projection.DailyStatsProjection;
import com.nanolend.readmodel.projection.EventHistoryProjection;
import com.nanolend.readmodel.projection.LoanSummaryProjection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@ConditionalOnProperty(name = "nanolend.consumer-mode", havingValue = "kafka", matchIfMissing = true)
@RequiredArgsConstructor
public class LoanEventConsumer {

    private final ObjectMapper objectMapper;
    private final LoanSummaryProjection loanSummaryProjection;
    private final DailyStatsProjection dailyStatsProjection;
    private final Customer360Projection customer360Projection;
    private final EventHistoryProjection eventHistoryProjection;

    @KafkaListener(topics = "loan-events", groupId = "read-model-builder")
    public void consume(ConsumerRecord<String, String> record, Acknowledgment ack) {
        try {
            LoanEvent event = objectMapper.readValue(record.value(), LoanEvent.class);

            // Set correlation ID for structured logging
            if (event.getCorrelationId() != null) {
                MDC.put("correlationId", event.getCorrelationId());
            }

            log.info("Received loan event: type={}, loanId={}, customer={}",
                    event.getEventType(), event.getLoanId(), event.getCustomerNumber());

            // Route to all projection updaters
            loanSummaryProjection.handle(event);
            dailyStatsProjection.handle(event);
            customer360Projection.handle(event);
            eventHistoryProjection.handle(event);

            ack.acknowledge();
            log.debug("Successfully processed and acknowledged event: {}", event.getId());

        } catch (Exception e) {
            log.error("Failed to process loan event from partition={}, offset={}: {}",
                    record.partition(), record.offset(), e.getMessage(), e);
            // Do not acknowledge — message will be redelivered
        } finally {
            MDC.remove("correlationId");
        }
    }
}
