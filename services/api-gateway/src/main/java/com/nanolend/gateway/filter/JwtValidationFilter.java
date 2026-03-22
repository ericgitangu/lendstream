package com.nanolend.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

@Slf4j
@Component
public class JwtValidationFilter implements GlobalFilter, Ordered {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final List<String> SKIP_PATHS = List.of(
            "/actuator/",
            "/api/v1/score/health"
    );

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        if (shouldSkipValidation(path)) {
            return chain.filter(exchange);
        }

        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        // Demo mode: pass through if no auth header
        if (authHeader == null || authHeader.isBlank()) {
            log.debug("No Authorization header present, passing through (demo mode)");
            return chain.filter(exchange);
        }

        if (!authHeader.startsWith(BEARER_PREFIX)) {
            log.warn("Invalid Authorization header format");
            return unauthorized(exchange);
        }

        String token = authHeader.substring(BEARER_PREFIX.length());

        try {
            JwtClaims claims = validateToken(token);

            ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                    .header("X-User-Id", claims.subject)
                    .header("X-User-Email", claims.email != null ? claims.email : "")
                    .header("X-User-Roles", claims.roles != null ? claims.roles : "")
                    .build();

            ServerWebExchange mutatedExchange = exchange.mutate()
                    .request(mutatedRequest)
                    .build();

            return chain.filter(mutatedExchange);

        } catch (JwtValidationException e) {
            log.warn("JWT validation failed: {}", e.getMessage());
            return unauthorized(exchange);
        }
    }

    @Override
    public int getOrder() {
        return 0;
    }

    private boolean shouldSkipValidation(String path) {
        return SKIP_PATHS.stream().anyMatch(path::startsWith);
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }

    JwtClaims validateToken(String token) throws JwtValidationException {
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new JwtValidationException("Invalid JWT format: expected 3 parts, got " + parts.length);
        }

        String headerPayload = parts[0] + "." + parts[1];

        // Verify signature using HMAC-SHA256
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKeySpec = new SecretKeySpec(
                    jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(secretKeySpec);
            byte[] signatureBytes = mac.doFinal(headerPayload.getBytes(StandardCharsets.UTF_8));
            String computedSignature = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(signatureBytes);

            if (!computedSignature.equals(parts[2])) {
                throw new JwtValidationException("Invalid JWT signature");
            }
        } catch (JwtValidationException e) {
            throw e;
        } catch (Exception e) {
            throw new JwtValidationException("Failed to verify JWT signature: " + e.getMessage());
        }

        // Decode payload
        String payloadJson;
        try {
            byte[] decodedPayload = Base64.getUrlDecoder().decode(parts[1]);
            payloadJson = new String(decodedPayload, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new JwtValidationException("Failed to decode JWT payload: " + e.getMessage());
        }

        // Parse claims (simple JSON parsing without external library)
        JwtClaims claims = parseClaimsFromJson(payloadJson);

        // Check expiration
        if (claims.exp > 0 && Instant.now().getEpochSecond() > claims.exp) {
            throw new JwtValidationException("JWT token has expired");
        }

        return claims;
    }

    private JwtClaims parseClaimsFromJson(String json) throws JwtValidationException {
        JwtClaims claims = new JwtClaims();
        try {
            // Remove braces and split by commas (handles simple flat JSON)
            String trimmed = json.trim();
            if (trimmed.startsWith("{")) trimmed = trimmed.substring(1);
            if (trimmed.endsWith("}")) trimmed = trimmed.substring(0, trimmed.length() - 1);

            for (String pair : splitJsonPairs(trimmed)) {
                String[] kv = pair.split(":", 2);
                if (kv.length != 2) continue;
                String key = kv[0].trim().replace("\"", "");
                String value = kv[1].trim().replace("\"", "");

                switch (key) {
                    case "sub" -> claims.subject = value;
                    case "email" -> claims.email = value;
                    case "roles" -> claims.roles = value;
                    case "exp" -> {
                        try {
                            claims.exp = Long.parseLong(value);
                        } catch (NumberFormatException ignored) {
                        }
                    }
                    case "iat" -> {
                        try {
                            claims.iat = Long.parseLong(value);
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
            }
        } catch (Exception e) {
            throw new JwtValidationException("Failed to parse JWT claims: " + e.getMessage());
        }
        return claims;
    }

    private List<String> splitJsonPairs(String json) {
        java.util.ArrayList<String> pairs = new java.util.ArrayList<>();
        int depth = 0;
        StringBuilder current = new StringBuilder();
        for (char c : json.toCharArray()) {
            if (c == '{' || c == '[') depth++;
            else if (c == '}' || c == ']') depth--;
            else if (c == ',' && depth == 0) {
                pairs.add(current.toString());
                current = new StringBuilder();
                continue;
            }
            current.append(c);
        }
        if (!current.isEmpty()) pairs.add(current.toString());
        return pairs;
    }

    static class JwtClaims {
        String subject;
        String email;
        String roles;
        long exp;
        long iat;
    }

    static class JwtValidationException extends Exception {
        JwtValidationException(String message) {
            super(message);
        }
    }
}
