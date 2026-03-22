package com.nanolend.loan.client;

import com.nanolend.loan.dto.ScoreInitiateRequest;
import com.nanolend.loan.dto.ScoreInitiateResponse;
import com.nanolend.loan.dto.ScoreResponse;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Slf4j
@Component
public class ScoringClient {

    private final RestTemplate restTemplate;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final String scoringEngineUrl;
    private final Timer scoringLatencyTimer;

    public ScoringClient(RestTemplate restTemplate,
                         KafkaTemplate<String, String> kafkaTemplate,
                         @Value("${nanolend.scoring-engine.url}") String scoringEngineUrl,
                         MeterRegistry meterRegistry) {
        this.restTemplate = restTemplate;
        this.kafkaTemplate = kafkaTemplate;
        this.scoringEngineUrl = scoringEngineUrl;
        this.scoringLatencyTimer = Timer.builder("scoring_latency_seconds")
                .description("Time taken for scoring engine calls")
                .register(meterRegistry);
    }

    @CircuitBreaker(name = "scoring-engine", fallbackMethod = "initiateScoreFallback")
    public ScoreInitiateResponse initiateScore(String customerNumber) {
        log.info("Initiating score for customer: {}", customerNumber);

        return scoringLatencyTimer.record(() -> {
            ScoreInitiateRequest request = ScoreInitiateRequest.builder()
                    .customerNumber(customerNumber)
                    .build();

            ScoreInitiateResponse response = restTemplate.postForObject(
                    scoringEngineUrl + "/api/v1/score/initiate",
                    request,
                    ScoreInitiateResponse.class
            );

            log.info("Score initiated, token: {}", response != null ? response.getToken() : "null");
            return response;
        });
    }

    @CircuitBreaker(name = "scoring-engine", fallbackMethod = "queryScoreFallback")
    public ScoreResponse queryScore(String token) {
        log.info("Querying score for token: {}", token);

        return scoringLatencyTimer.record(() -> {
            ScoreResponse response = restTemplate.getForObject(
                    scoringEngineUrl + "/api/v1/score/{token}",
                    ScoreResponse.class,
                    token
            );

            log.info("Score query result - score: {}, exclusion: {}",
                    response != null ? response.getScore() : "null",
                    response != null ? response.getExclusion() : "null");
            return response;
        });
    }

    /**
     * Fire-and-forget score adjustment after repayment or loan lifecycle events.
     * Runs asynchronously; failures are logged but never propagate to the caller.
     */
    @Async
    public void adjustScore(String customerNumber, Long loanId, String action, int adjustment) {
        try {
            log.info("Adjusting score for customer: {}, loanId: {}, action: {}, adjustment: {}",
                    customerNumber, loanId, action, adjustment);

            Map<String, Object> body = Map.of(
                    "customerNumber", customerNumber,
                    "loanId", loanId,
                    "action", action,
                    "adjustment", adjustment
            );

            restTemplate.postForObject(
                    scoringEngineUrl + "/api/v1/score/adjust",
                    body,
                    Void.class
            );

            log.info("Score adjustment successful for customer: {}, action: {}", customerNumber, action);
        } catch (Exception e) {
            log.warn("Score adjustment failed for customer: {}, action: {}. Error: {}",
                    customerNumber, action, e.getMessage());
        }
    }

    @SuppressWarnings("unused")
    private ScoreInitiateResponse initiateScoreFallback(String customerNumber, Throwable t) {
        log.warn("Scoring engine unavailable for initiate, falling back to Kafka queue. Error: {}", t.getMessage());

        String message = String.format("{\"action\":\"INITIATE_SCORE\",\"customerNumber\":\"%s\"}", customerNumber);
        kafkaTemplate.send("scoring-fallback", customerNumber, message);

        return ScoreInitiateResponse.builder()
                .token("FALLBACK-" + customerNumber + "-" + System.currentTimeMillis())
                .status("QUEUED")
                .build();
    }

    @SuppressWarnings("unused")
    private ScoreResponse queryScoreFallback(String token, Throwable t) {
        log.warn("Scoring engine unavailable for query, falling back. Error: {}", t.getMessage());

        String message = String.format("{\"action\":\"QUERY_SCORE\",\"token\":\"%s\"}", token);
        kafkaTemplate.send("scoring-fallback", token, message);

        return null;
    }
}
