package com.nanolend.gateway.filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.publisher.Mono;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JwtValidationFilterTest {

    private JwtValidationFilter filter;
    private GatewayFilterChain chain;
    private static final String SECRET = "test-secret-key";

    @BeforeEach
    void setUp() {
        filter = new JwtValidationFilter();
        ReflectionTestUtils.setField(filter, "jwtSecret", SECRET);
        chain = mock(GatewayFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());
    }

    @Test
    void shouldPassThroughWithNoAuthHeader() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/loans").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, chain).block();

        // No status set means it passed through to the chain
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void shouldSkipActuatorPaths() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/actuator/health")
                .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void shouldSkipScoringHealthPath() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/score/health")
                .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void shouldRejectInvalidBearerFormat() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/loans")
                .header(HttpHeaders.AUTHORIZATION, "Basic abc123")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldRejectMalformedToken() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/loans")
                .header(HttpHeaders.AUTHORIZATION, "Bearer not.a.valid.token.here")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldRejectExpiredToken() throws Exception {
        long expiredTime = Instant.now().getEpochSecond() - 3600; // 1 hour ago
        String token = createTestToken(
                "{\"sub\":\"user1\",\"email\":\"user@test.com\",\"roles\":\"USER\",\"exp\":" + expiredTime + "}");

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/loans")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldAcceptValidToken() throws Exception {
        long futureTime = Instant.now().getEpochSecond() + 3600; // 1 hour from now
        String token = createTestToken(
                "{\"sub\":\"user1\",\"email\":\"user@test.com\",\"roles\":\"ADMIN\",\"exp\":" + futureTime + "}");

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/loans")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, chain).block();

        // Should not set unauthorized status
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void shouldRejectTokenWithWrongSignature() throws Exception {
        long futureTime = Instant.now().getEpochSecond() + 3600;
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"sub\":\"user1\",\"exp\":" + futureTime + "}").getBytes(StandardCharsets.UTF_8));
        String token = header + "." + payload + ".wrong-signature";

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/loans")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldHaveOrderZero() {
        assertThat(filter.getOrder()).isEqualTo(0);
    }

    private String createTestToken(String payloadJson) throws Exception {
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        String headerPayload = header + "." + payload;

        Mac mac = Mac.getInstance("HmacSHA256");
        SecretKeySpec secretKeySpec = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        mac.init(secretKeySpec);
        byte[] signatureBytes = mac.doFinal(headerPayload.getBytes(StandardCharsets.UTF_8));
        String signature = Base64.getUrlEncoder().withoutPadding().encodeToString(signatureBytes);

        return headerPayload + "." + signature;
    }
}
