package com.nanolend.gateway.health;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.ReactiveHealthIndicator;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Map;

@Slf4j
@Component
public class DownstreamHealthIndicator implements ReactiveHealthIndicator {

    private final WebClient webClient;
    private final Map<String, String> downstreamServices;

    public DownstreamHealthIndicator(
            WebClient.Builder webClientBuilder,
            @Value("${downstream.loan-service.url:http://localhost:8080}") String loanServiceUrl,
            @Value("${downstream.scoring-engine.url:http://localhost:3000}") String scoringEngineUrl,
            @Value("${downstream.analytics.url:http://localhost:8084}") String analyticsUrl) {
        this.webClient = webClientBuilder.build();
        this.downstreamServices = Map.of(
                "loan-service", loanServiceUrl + "/actuator/health",
                "scoring-engine", scoringEngineUrl + "/api/v1/score/health",
                "analytics", analyticsUrl + "/actuator/health"
        );
    }

    @Override
    public Mono<Health> health() {
        return Flux.fromIterable(downstreamServices.entrySet())
                .flatMap(entry -> checkService(entry.getKey(), entry.getValue()))
                .collectMap(ServiceHealth::name, ServiceHealth::status)
                .map(statuses -> {
                    boolean allUp = statuses.values().stream().allMatch("UP"::equals);
                    Health.Builder builder = allUp ? Health.up() : Health.down();
                    statuses.forEach(builder::withDetail);
                    return builder.build();
                })
                .onErrorResume(ex -> {
                    log.error("Error checking downstream health", ex);
                    return Mono.just(Health.down().withException(ex).build());
                });
    }

    private Mono<ServiceHealth> checkService(String name, String url) {
        return webClient.get()
                .uri(url)
                .retrieve()
                .toBodilessEntity()
                .map(response -> new ServiceHealth(name, "UP"))
                .timeout(Duration.ofSeconds(3))
                .onErrorResume(ex -> {
                    log.debug("Downstream service {} is not reachable: {}", name, ex.getMessage());
                    return Mono.just(new ServiceHealth(name, "DOWN"));
                });
    }

    private record ServiceHealth(String name, String status) {
    }
}
