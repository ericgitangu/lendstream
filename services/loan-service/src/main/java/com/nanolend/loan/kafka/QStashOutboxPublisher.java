package com.nanolend.loan.kafka;

import com.nanolend.loan.entity.EventOutbox;
import com.nanolend.loan.repository.EventOutboxRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.util.List;

@Slf4j
@Component
@ConditionalOnProperty(name = "nanolend.publisher-mode", havingValue = "qstash")
public class QStashOutboxPublisher {

    private final EventOutboxRepository eventOutboxRepository;
    private final RestTemplate restTemplate;
    private final String qstashUrl;
    private final String qstashToken;
    private final String eventProcessorUrl;
    private final String readModelBuilderUrl;

    public QStashOutboxPublisher(
            EventOutboxRepository eventOutboxRepository,
            RestTemplate restTemplate,
            @Value("${nanolend.qstash.url}") String qstashUrl,
            @Value("${nanolend.qstash.token}") String qstashToken,
            @Value("${nanolend.qstash.event-processor-url}") String eventProcessorUrl,
            @Value("${nanolend.qstash.read-model-builder-url}") String readModelBuilderUrl) {
        this.eventOutboxRepository = eventOutboxRepository;
        this.restTemplate = restTemplate;
        this.qstashUrl = qstashUrl;
        this.qstashToken = qstashToken;
        this.eventProcessorUrl = eventProcessorUrl;
        this.readModelBuilderUrl = readModelBuilderUrl;
    }

    @Scheduled(fixedRate = 5000)
    @Transactional
    public void publishPendingEvents() {
        List<EventOutbox> unpublished = eventOutboxRepository.findByPublishedFalseOrderByCreatedAtAsc();

        if (unpublished.isEmpty()) {
            return;
        }

        log.debug("Found {} unpublished events to publish via QStash", unpublished.size());

        for (EventOutbox event : unpublished) {
            try {
                // Fan out to both consumers via QStash
                publishToQStash(eventProcessorUrl, event);
                publishToQStash(readModelBuilderUrl, event);

                event.setPublished(true);
                eventOutboxRepository.save(event);

                log.info("Published event {} (type: {}) via QStash to both consumers",
                        event.getId(), event.getEventType());

            } catch (Exception e) {
                log.error("Error publishing event {} via QStash: {}", event.getId(), e.getMessage());
            }
        }
    }

    private void publishToQStash(String destinationUrl, EventOutbox event) {
        // QStash publish API: POST https://qstash.upstash.io/v2/publish/{destination}
        String publishUrl = qstashUrl + "/v2/publish/" + destinationUrl + "/internal/events";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(qstashToken);
        headers.set("Upstash-Retries", "3");
        headers.set("Upstash-Content-Type", "application/json");

        HttpEntity<String> request = new HttpEntity<>(event.getPayload(), headers);

        ResponseEntity<String> response = restTemplate.exchange(
                publishUrl, HttpMethod.POST, request, String.class);

        if (!response.getStatusCode().is2xxSuccessful()) {
            throw new RuntimeException("QStash publish failed: " + response.getStatusCode());
        }
    }
}
