package com.nanolend.eventprocessor.producer;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DlqProducerTest {

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    @InjectMocks
    private DlqProducer dlqProducer;

    @Test
    void shouldSendMessageToDlqWithErrorHeaders() {
        RecordMetadata metadata = new RecordMetadata(
                new TopicPartition("loan-events-dlq", 0), 0, 0, 0, 0, 0);
        SendResult<String, String> sendResult = new SendResult<>(null, metadata);
        CompletableFuture<SendResult<String, String>> future = CompletableFuture.completedFuture(sendResult);

        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(future);

        dlqProducer.sendToDlq("key-1", "{\"data\":\"test\"}", "Processing failed", "corr-123");

        ArgumentCaptor<ProducerRecord<String, String>> captor = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafkaTemplate).send(captor.capture());

        ProducerRecord<String, String> captured = captor.getValue();
        assertThat(captured.topic()).isEqualTo("loan-events-dlq");
        assertThat(captured.key()).isEqualTo("key-1");
        assertThat(captured.value()).isEqualTo("{\"data\":\"test\"}");

        String errorHeader = new String(captured.headers().lastHeader("dlq.error").value(), StandardCharsets.UTF_8);
        assertThat(errorHeader).isEqualTo("Processing failed");

        String corrHeader = new String(captured.headers().lastHeader("X-Correlation-ID").value(), StandardCharsets.UTF_8);
        assertThat(corrHeader).isEqualTo("corr-123");

        assertThat(captured.headers().lastHeader("dlq.timestamp")).isNotNull();
        assertThat(captured.headers().lastHeader("dlq.original-topic")).isNotNull();
    }

    @Test
    void shouldSendToDlqWithoutCorrelationIdWhenNull() {
        RecordMetadata metadata = new RecordMetadata(
                new TopicPartition("loan-events-dlq", 0), 0, 0, 0, 0, 0);
        SendResult<String, String> sendResult = new SendResult<>(null, metadata);
        CompletableFuture<SendResult<String, String>> future = CompletableFuture.completedFuture(sendResult);

        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(future);

        dlqProducer.sendToDlq("key-2", "{}", "Error", null);

        ArgumentCaptor<ProducerRecord<String, String>> captor = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafkaTemplate).send(captor.capture());

        ProducerRecord<String, String> captured = captor.getValue();
        assertThat(captured.headers().lastHeader("X-Correlation-ID")).isNull();
    }
}
