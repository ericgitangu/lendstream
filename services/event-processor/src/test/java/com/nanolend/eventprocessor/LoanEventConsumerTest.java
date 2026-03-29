package com.nanolend.eventprocessor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nanolend.eventprocessor.domain.LoanEvent;
import com.nanolend.eventprocessor.repository.EventLogRepository;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.bean.MockBean;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@SpringBootTest
@EmbeddedKafka(
        partitions = 1,
        topics = {"loan-events", "loan-events-dlq"},
        brokerProperties = {"listeners=PLAINTEXT://localhost:0", "port=0"}
)
@DirtiesContext
class LoanEventConsumerTest {

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private EventLogRepository eventLogRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EmbeddedKafkaBroker embeddedKafkaBroker;

    @MockBean
    private StringRedisTemplate stringRedisTemplate;

    @MockBean
    private ValueOperations<String, String> valueOperations;

    @BeforeEach
    void setUp() {
        eventLogRepository.deleteAll();
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment(anyString())).thenReturn(1L);
        when(valueOperations.increment(anyString(), anyLong())).thenReturn(1L);
        when(valueOperations.get(anyString())).thenReturn("1");
    }

    @Test
    void shouldProcessLoanCreatedEvent() throws Exception {
        String eventId = UUID.randomUUID().toString();
        LoanEvent event = buildEvent(eventId, "LOAN_CREATED");
        String json = objectMapper.writeValueAsString(event);

        ProducerRecord<String, String> record = new ProducerRecord<>("loan-events", null, event.getLoanId().toString(), json);
        record.headers().add(new RecordHeader("X-Correlation-ID", "test-corr-123".getBytes(StandardCharsets.UTF_8)));

        kafkaTemplate.send(record).get(10, TimeUnit.SECONDS);

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            assertThat(eventLogRepository.existsByEventId(eventId)).isTrue();
        });

        assertThat(eventLogRepository.count()).isEqualTo(1);
    }

    @Test
    void shouldBeIdempotent_sameEventProcessedTwice() throws Exception {
        String eventId = UUID.randomUUID().toString();
        LoanEvent event = buildEvent(eventId, "LOAN_APPROVED");
        String json = objectMapper.writeValueAsString(event);

        // Send the same event twice
        ProducerRecord<String, String> record1 = new ProducerRecord<>("loan-events", event.getLoanId().toString(), json);
        ProducerRecord<String, String> record2 = new ProducerRecord<>("loan-events", event.getLoanId().toString(), json);

        kafkaTemplate.send(record1).get(10, TimeUnit.SECONDS);

        // Wait for first event to be processed
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            assertThat(eventLogRepository.existsByEventId(eventId)).isTrue();
        });

        // Send the duplicate
        kafkaTemplate.send(record2).get(10, TimeUnit.SECONDS);

        // Give time for the duplicate to be (not) processed
        Thread.sleep(3000);

        // Should still be exactly 1 entry
        assertThat(eventLogRepository.count()).isEqualTo(1);
    }

    @Test
    void shouldRouteInvalidEventToDlq() throws Exception {
        String invalidJson = "{\"invalid\": true}";
        ProducerRecord<String, String> record = new ProducerRecord<>("loan-events", "bad-key", invalidJson);

        kafkaTemplate.send(record).get(10, TimeUnit.SECONDS);

        // Verify DLQ receives the message
        Map<String, Object> consumerProps = KafkaTestUtils.consumerProps("dlq-test-group", "true", embeddedKafkaBroker);
        consumerProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");

        ConsumerFactory<String, String> cf = new DefaultKafkaConsumerFactory<>(consumerProps);
        Consumer<String, String> dlqConsumer = cf.createConsumer();
        dlqConsumer.subscribe(Collections.singletonList("loan-events-dlq"));

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            ConsumerRecords<String, String> records = dlqConsumer.poll(Duration.ofMillis(500));
            assertThat(records.count()).isGreaterThan(0);
        });

        dlqConsumer.close();

        // No event_log entry should be created for invalid events
        assertThat(eventLogRepository.count()).isEqualTo(0);
    }

    @Test
    void shouldProcessAllEventTypes() throws Exception {
        String[] eventTypes = {"LOAN_CREATED", "LOAN_APPROVED", "LOAN_REJECTED", "LOAN_REPAID", "LOAN_DEFAULTED"};

        for (String eventType : eventTypes) {
            String eventId = UUID.randomUUID().toString();
            LoanEvent event = buildEvent(eventId, eventType);
            String json = objectMapper.writeValueAsString(event);
            kafkaTemplate.send("loan-events", event.getLoanId().toString(), json).get(10, TimeUnit.SECONDS);
        }

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            assertThat(eventLogRepository.count()).isEqualTo(5);
        });
    }

    @Test
    void shouldSendUnknownEventTypeToDlq() throws Exception {
        String eventId = UUID.randomUUID().toString();
        LoanEvent event = buildEvent(eventId, "UNKNOWN_TYPE");
        String json = objectMapper.writeValueAsString(event);

        kafkaTemplate.send("loan-events", event.getLoanId().toString(), json).get(10, TimeUnit.SECONDS);

        // Verify DLQ receives the message
        Map<String, Object> consumerProps = KafkaTestUtils.consumerProps("dlq-unknown-test", "true", embeddedKafkaBroker);
        consumerProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");

        ConsumerFactory<String, String> cf = new DefaultKafkaConsumerFactory<>(consumerProps);
        Consumer<String, String> dlqConsumer = cf.createConsumer();
        dlqConsumer.subscribe(Collections.singletonList("loan-events-dlq"));

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            ConsumerRecords<String, String> records = dlqConsumer.poll(Duration.ofMillis(500));
            assertThat(records.count()).isGreaterThan(0);
        });

        dlqConsumer.close();

        // No event_log entry for unknown types
        assertThat(eventLogRepository.count()).isEqualTo(0);
    }

    private LoanEvent buildEvent(String eventId, String eventType) {
        return LoanEvent.builder()
                .id(eventId)
                .loanId(1001L)
                .customerNumber("CUST-001")
                .eventType(eventType)
                .amount(new BigDecimal("50000.00"))
                .score(720)
                .status("ACTIVE")
                .timestamp(Instant.now())
                .correlationId(UUID.randomUUID().toString())
                .build();
    }
}
