package com.olive.platform.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Component
public class JwtAuthenticationGlobalFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationGlobalFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String CORRELATION_HEADER = "X-Correlation-Id";

    private static final List<String> UNTRUSTED_IDENTITY_HEADERS = List.of(
            "X-Auth-User-Id",
            "X-Auth-User-Email",
            "X-Auth-User-Role"
    );

    private static final List<String> BLOCKED_INTERNAL_PATHS = List.of(
            "/internal/",
            "/actuator/gateway",
            "/actuator/env",
            "/actuator/beans",
            "/actuator/heapdump",
            "/actuator/configprops"
    );

    private static final List<String> PUBLIC_PATHS = List.of(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/refresh",
            "/actuator/health",
            "/actuator/prometheus",
            "/swagger-ui",
            "/v3/api-docs",
            "/webjars"
    );

    private final JwtTokenValidator jwtTokenValidator;
    private final long maxRequestBytes;

    public JwtAuthenticationGlobalFilter(JwtTokenValidator jwtTokenValidator) {
        this(jwtTokenValidator, 10_485_760L);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public JwtAuthenticationGlobalFilter(
            JwtTokenValidator jwtTokenValidator,
            @Value("${app.gateway.max-request-bytes:10485760}") long maxRequestBytes
    ) {
        this.jwtTokenValidator = jwtTokenValidator;
        this.maxRequestBytes = maxRequestBytes;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        String correlationId = resolveCorrelationId(request);

        applySecurityHeaders(exchange.getResponse(), correlationId);

        // Block internal-only routes from external access (OWASP API9 / A01)
        if (isBlockedInternalPath(path)) {
            log.warn("Blocked internal route access path={} correlationId={}", path, correlationId);
            return writeError(exchange, HttpStatus.FORBIDDEN, "INTERNAL_ROUTE_FORBIDDEN",
                    "Access to internal route is forbidden", path, correlationId);
        }

        // Enforce max payload size (10 MB default) before forwarding (TC13)
        long contentLength = request.getHeaders().getContentLength();
        if (contentLength > maxRequestBytes) {
            log.warn("Rejected oversized request contentLength={} max={} path={} correlationId={}",
                    contentLength, maxRequestBytes, path, correlationId);
            return writeError(exchange, HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE",
                    "Request payload exceeds maximum allowed size of " + maxRequestBytes + " bytes",
                    path, correlationId);
        }

        // Always strip untrusted client-supplied identity headers
        ServerHttpRequest sanitizedRequest = request.mutate()
                .headers(headers -> UNTRUSTED_IDENTITY_HEADERS.forEach(headerName -> headers.remove(headerName)))
                .header(CORRELATION_HEADER, correlationId)
                .build();

        if (HttpMethod.OPTIONS.equals(request.getMethod()) || isPublicPath(path)) {
            return chain.filter(exchange.mutate().request(sanitizedRequest).build());
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            return writeError(exchange, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
                    "Missing or malformed Authorization Bearer token", path, correlationId);
        }

        String token = authHeader.substring(BEARER_PREFIX.length()).trim();
        try {
            Claims claims = jwtTokenValidator.validateAndExtractClaims(token);
            String userId = claims.getSubject();
            String email = claims.get("email", String.class);
            String role = claims.get("role", String.class);

            ServerHttpRequest mutatedRequest = sanitizedRequest.mutate()
                    .header("X-Auth-User-Id", userId != null ? userId : "")
                    .header("X-Auth-User-Email", email != null ? email : "")
                    .header("X-Auth-User-Role", role != null ? role : "")
                    .build();

            return chain.filter(exchange.mutate().request(mutatedRequest).build());
        } catch (JwtException | IllegalArgumentException ex) {
            log.warn("Rejected JWT at gateway for path={} correlationId={}: {}", path, correlationId, ex.getMessage());
            return writeError(exchange, HttpStatus.UNAUTHORIZED, "INVALID_TOKEN",
                    "Invalid or expired access token", path, correlationId);
        }
    }

    private void applySecurityHeaders(ServerHttpResponse response, String correlationId) {
        HttpHeaders headers = response.getHeaders();
        headers.set(CORRELATION_HEADER, correlationId);
        headers.set("X-Content-Type-Options", "nosniff");
        headers.set("X-Frame-Options", "DENY");
        headers.set("Referrer-Policy", "no-referrer");
    }

    private boolean isBlockedInternalPath(String path) {
        return BLOCKED_INTERNAL_PATHS.stream().anyMatch(path::startsWith);
    }

    private boolean isPublicPath(String path) {
        return PUBLIC_PATHS.stream().anyMatch(path::startsWith);
    }

    private String resolveCorrelationId(ServerHttpRequest request) {
        String existing = request.getHeaders().getFirst(CORRELATION_HEADER);
        return (existing != null && !existing.isBlank()) ? existing.trim() : UUID.randomUUID().toString();
    }

    private Mono<Void> writeError(
            ServerWebExchange exchange,
            HttpStatus status,
            String code,
            String message,
            String path,
            String correlationId
    ) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = """
                {"timestamp":"%s","status":%d,"code":"%s","error":"%s","message":"%s","path":"%s","correlationId":"%s"}
                """.formatted(Instant.now(), status.value(), code, status.getReasonPhrase(), message, path, correlationId);
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
