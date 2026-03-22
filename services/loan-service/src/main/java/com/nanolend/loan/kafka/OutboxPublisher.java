package com.nanolend.loan.kafka;

import com.nanolend.loan.entity.EventOutbox;
import com.nanolend.loan.filter.CorrelationIdFilter;
import com.nanolend.loan.repository.EventOutboxRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@ConditionalOnProperty(name = "nanolend.publisher-mode", havingValue = "kafka", matchIfMissing = true)
@RequiredArgsConstructor
public class OutboxPublisher {

    private final EventOutboxRepository eventOutboxRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @Value("${nanolend.kafka.topic.loan-events}")
    private String loanEventsTopic;

    @Scheduled(fixedRate = 5000)
    @Transactional
    public void publishPendingEvents() {
        List<EventOutbox> unpublished = eventOutboxRepository.findByPublishedFalseOrderByCreatedAtAsc();

        if (unpublished.isEmpty()) {
            return;
        }

        log.debug("Found {} unpublished events to process", unpublished.size());

        for (EventOutbox event : unpublished) {
            try {
                String correlationId = MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY);
                if (correlationId == null) {
                    correlationId = UUID.randomUUID().toString();
                }

                ProducerRecord<String, String> record = new ProducerRecord<>(
                        loanEventsTopic,
                        event.getAggregateId(),
                        event.getPayload()
                );

                record.headers().add(new RecordHeader(
                        "X-Correlation-ID",
                        correlationId.getBytes(StandardCharsets.UTF_8)
                ));
                record.headers().add(new RecordHeader(
                        "X-Event-Type",
                        event.getEventType().getBytes(StandardCharsets.UTF_8)
                ));

                kafkaTemplate.send(record).whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish event {} to Kafka", event.getId(), ex);
                    } else {
                        log.info("Published event {} (type: {}) to topic {} partition {} offset {}",
                                event.getId(),
                                event.getEventType(),
                                result.getRecordMetadata().topic(),
                                result.getRecordMetadata().partition(),
                                result.getRecordMetadata().offset());
                    }
                });

                event.setPublished(true);
                eventOutboxRepository.save(event);

            } catch (Exception e) {
                log.error("Error publishing event {}: {}", event.getId(), e.getMessage());
            }
        }
    }
}
