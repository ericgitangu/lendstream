package com.nanolend.gateway.filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CorrelationIdFilterTest {

    private CorrelationIdFilter filter;
    private GatewayFilterChain chain;

    @BeforeEach
    void setUp() {
        filter = new CorrelationIdFilter();
        chain = mock(GatewayFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());
    }

    @Test
    void shouldGenerateCorrelationIdWhenAbsent() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/loans")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, chain).block();

        HttpHeaders responseHeaders = exchange.getResponse().getHeaders();
        List<String> correlationIds = responseHeaders.get(CorrelationIdFilter.CORRELATION_ID_HEADER);

        assertThat(correlationIds).isNotNull().hasSize(1);
        // Verify it is a valid UUID
        assertThat(correlationIds.get(0)).satisfies(id -> {
            UUID.fromString(id); // throws if not valid UUID
        });
    }

    @Test
    void shouldPreserveExistingCorrelationId() {
        String existingId = "existing-correlation-id-12345";
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/loans")
                .header(CorrelationIdFilter.CORRELATION_ID_HEADER, existingId)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, chain).block();

        HttpHeaders responseHeaders = exchange.getResponse().getHeaders();
        List<String> correlationIds = responseHeaders.get(CorrelationIdFilter.CORRELATION_ID_HEADER);

        assertThat(correlationIds).isNotNull().hasSize(1);
        assertThat(correlationIds.get(0)).isEqualTo(existingId);
    }

    @Test
    void shouldGenerateCorrelationIdWhenHeaderIsBlank() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/loans")
                .header(CorrelationIdFilter.CORRELATION_ID_HEADER, "   ")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, chain).block();

        HttpHeaders responseHeaders = exchange.getResponse().getHeaders();
        List<String> correlationIds = responseHeaders.get(CorrelationIdFilter.CORRELATION_ID_HEADER);

        assertThat(correlationIds).isNotNull().hasSize(1);
        assertThat(correlationIds.get(0)).isNotBlank();
        assertThat(correlationIds.get(0).trim()).isNotEqualTo("");
    }

    @Test
    void shouldHaveOrderMinusOne() {
        assertThat(filter.getOrder()).isEqualTo(-1);
    }
}
