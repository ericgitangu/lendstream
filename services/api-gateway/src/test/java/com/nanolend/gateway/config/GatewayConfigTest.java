package com.nanolend.gateway.config;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import static org.assertj.core.api.Assertions.assertThat;

class GatewayConfigTest {

    @Test
    void ipKeyResolverShouldResolveRemoteAddress() {
        GatewayConfig config = new GatewayConfig();
        KeyResolver resolver = config.ipKeyResolver();

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/loans").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        String key = resolver.resolve(exchange).block();

        // MockServerHttpRequest uses 127.0.0.1 as default remote address
        assertThat(key).isNotNull();
        assertThat(key).isNotEmpty();
    }
}
