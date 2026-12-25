package com.olive.platform.gateway.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GatewaySecurityFiltersTest {

    private static final String TEST_SECRET =
            "b2xpdmUtZGlzZWFzZS1wbGF0Zm9ybS1zdXBlci1zZWN1cmUtand0LXNlY3JldC1rZXktMjAyNi1vbHYy";
    private static final String WRONG_SECRET =
            "d3Jvbmctc2VjcmV0LWtleS1mb3Itc2lnbmF0dXJlLXRlc3RpbmctMjAyNi1vbHYyLXNtYXJ0b2xpdmU=";

    private final JwtTokenValidator validator = new JwtTokenValidator(TEST_SECRET);
    private final JwtAuthenticationGlobalFilter authFilter = new JwtAuthenticationGlobalFilter(validator, 10_485_760L);

    @Test
    void shouldStripSpoofedIdentityHeadersOnPublicRoute() {
        MockServerHttpRequest request = MockServerHttpRequest.post("/api/auth/login")
                .header("X-Auth-User-Id", UUID.randomUUID().toString())
                .header("X-Auth-User-Role", "ROLE_ADMIN")
                .header("X-Auth-User-Email", "attacker@evil.test")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        AtomicReference<HttpHeaders> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwarded.set(ex.getRequest().getHeaders());
            return Mono.empty();
        };

        authFilter.filter(exchange, chain).block();

        assertNull(forwarded.get().getFirst("X-Auth-User-Id"));
        assertNull(forwarded.get().getFirst("X-Auth-User-Role"));
        assertNull(forwarded.get().getFirst("X-Auth-User-Email"));
        assertEquals("nosniff", exchange.getResponse().getHeaders().getFirst("X-Content-Type-Options"));
        assertEquals("DENY", exchange.getResponse().getHeaders().getFirst("X-Frame-Options"));
    }

    @Test
    void shouldRejectBlockedInternalRouteWith403() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/internal/admin-sync").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        authFilter.filter(exchange, ex -> Mono.empty()).block();

        assertEquals(HttpStatus.FORBIDDEN, exchange.getResponse().getStatusCode());
    }

    @Test
    void shouldRejectOversizedPayloadWith413() {
        MockServerHttpRequest request = MockServerHttpRequest.post("/api/plant-images")
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(15_000_000L))
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        authFilter.filter(exchange, ex -> Mono.empty()).block();

        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, exchange.getResponse().getStatusCode());
    }

    @Test
    void shouldRejectExpiredAndInvalidSignatureTokensWith401() {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(TEST_SECRET));
        String expiredJwt = Jwts.builder()
                .subject(UUID.randomUUID().toString())
                .claim("role", "ROLE_FARMER")
                .issuedAt(Date.from(Instant.now().minusSeconds(600)))
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(key)
                .compact();

        MockServerWebExchange expiredExchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/alerts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredJwt)
                        .build());
        authFilter.filter(expiredExchange, ex -> Mono.empty()).block();
        assertEquals(HttpStatus.UNAUTHORIZED, expiredExchange.getResponse().getStatusCode());

        SecretKey wrongKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(WRONG_SECRET));
        String tamperedJwt = Jwts.builder()
                .subject(UUID.randomUUID().toString())
                .claim("role", "ROLE_ADMIN")
                .issuedAt(Date.from(Instant.now()))
                .expiration(Date.from(Instant.now().plusSeconds(600)))
                .signWith(wrongKey)
                .compact();

        MockServerWebExchange tamperedExchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/alerts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tamperedJwt)
                        .build());
        authFilter.filter(tamperedExchange, ex -> Mono.empty()).block();
        assertEquals(HttpStatus.UNAUTHORIZED, tamperedExchange.getResponse().getStatusCode());
    }

    @Test
    void shouldReturn429WhenRateLimitExceeded() {
        GatewayRateLimitFilter rateLimiter = new GatewayRateLimitFilter(true, 3, 60);

        for (int i = 0; i < 3; i++) {
            MockServerWebExchange okEx = MockServerWebExchange.from(
                    MockServerHttpRequest.get("/api/disease-diagnoses")
                            .header("X-Forwarded-For", "192.0.2.55")
                            .build());
            rateLimiter.filter(okEx, ex -> Mono.empty()).block();
            assertNull(okEx.getResponse().getStatusCode());
        }

        MockServerWebExchange blockedEx = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/disease-diagnoses")
                        .header("X-Forwarded-For", "192.0.2.55")
                        .build());
        rateLimiter.filter(blockedEx, ex -> Mono.empty()).block();

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, blockedEx.getResponse().getStatusCode());
        assertEquals("3", blockedEx.getResponse().getHeaders().getFirst("X-RateLimit-Limit"));
    }
}
