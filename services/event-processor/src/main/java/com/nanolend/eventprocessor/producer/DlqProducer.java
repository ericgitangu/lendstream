package com.nanolend.eventprocessor.producer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

@Component
@RequiredArgsConstructor
@Slf4j
public class DlqProducer {

    private static final String DLQ_TOPIC = "loan-events-dlq";

    private final KafkaTemplate<String, String> kafkaTemplate;

    public void sendToDlq(String key, String value, String errorMessage, String correlationId) {
        ProducerRecord<String, String> record = new ProducerRecord<>(DLQ_TOPIC, key, value);

        record.headers().add(new RecordHeader("dlq.error", errorMessage.getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader("dlq.timestamp", Instant.now().toString().getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader("dlq.original-topic", "loan-events".getBytes(StandardCharsets.UTF_8)));

        if (correlationId != null) {
            record.headers().add(new RecordHeader("X-Correlation-ID", correlationId.getBytes(StandardCharsets.UTF_8)));
        }

        kafkaTemplate.send(record).whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to send message to DLQ topic={} key={}", DLQ_TOPIC, key, ex);
            } else {
                log.info("Sent failed event to DLQ topic={} key={} offset={}",
                        DLQ_TOPIC, key, result.getRecordMetadata().offset());
            }
        });
    }
}
