package com.foodrescue.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import reactor.core.publisher.Mono;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class JwtGlobalFilter implements GlobalFilter {

    private static final Set<String> PUBLIC_AUTH_PATHS =
            Set.of("/api/auth/register", "/api/auth/login");
    private static final String USER_HEADER_PREFIX = "x-user-";

    private final javax.crypto.SecretKey signingKey;
    private final ObjectMapper objectMapper;

    public JwtGlobalFilter(
            @Value("${app.jwt.secret}") String secret,
            ObjectMapper objectMapper) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest sanitizedRequest = exchange.getRequest().mutate()
                .headers(this::removeUserHeaders)
                .build();
        ServerWebExchange sanitizedExchange = exchange.mutate()
                .request(sanitizedRequest)
                .build();

        String path = sanitizedRequest.getURI().getPath();
        if (path.contains("/internal/")) {
            return writeError(sanitizedExchange, HttpStatus.FORBIDDEN,
                    "Internal endpoints are not accessible through the gateway");
        }
        if (isPublic(sanitizedRequest.getMethod(), path)) {
            return chain.filter(sanitizedExchange);
        }

        String authorization = sanitizedRequest.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return writeError(sanitizedExchange, HttpStatus.UNAUTHORIZED, "Bearer token is required");
        }

        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(authorization.substring("Bearer ".length()))
                    .getPayload();
            String userId = claims.getSubject();
            String role = claims.get("role", String.class);
            String name = claims.get("name", String.class);
            if (isBlank(userId) || isBlank(role) || isBlank(name)) {
                return writeError(sanitizedExchange, HttpStatus.UNAUTHORIZED, "Token is missing required claims");
            }

            ServerHttpRequest authenticatedRequest = sanitizedRequest.mutate()
                    .headers(headers -> {
                        headers.set("X-User-Id", userId);
                        headers.set("X-User-Role", role);
                        headers.set("X-User-Name", name);
                    })
                    .build();
            return chain.filter(sanitizedExchange.mutate().request(authenticatedRequest).build());
        } catch (JwtException | IllegalArgumentException exception) {
            return writeError(sanitizedExchange, HttpStatus.UNAUTHORIZED, "Invalid or expired token");
        }
    }

    private void removeUserHeaders(HttpHeaders headers) {
        for (String name : new ArrayList<>(headers.keySet())) {
            if (name.toLowerCase(Locale.ROOT).startsWith(USER_HEADER_PREFIX)) {
                headers.remove(name);
            }
        }
    }

    private boolean isPublic(HttpMethod method, String path) {
        if (HttpMethod.POST.equals(method) && PUBLIC_AUTH_PATHS.contains(path)) {
            return true;
        }
        if (HttpMethod.GET.equals(method)
                && (path.equals("/api/offers")
                || (path.startsWith("/api/offers/")
                && path.substring("/api/offers/".length()).indexOf('/') < 0
                && !path.endsWith("/mine")))) {
            return true;
        }
        return path.equals("/actuator/health")
                || path.startsWith("/actuator/health/")
                || path.equals("/v3/api-docs")
                || path.startsWith("/v3/api-docs/")
                || path.equals("/swagger-ui.html")
                || path.startsWith("/swagger-ui/")
                || path.startsWith("/webjars/");
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private Mono<Void> writeError(
            ServerWebExchange exchange,
            HttpStatus status,
            String message) {
        var response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        Map<String, Object> body = Map.of(
                "timestamp", Instant.now().toString(),
                "status", status.value(),
                "error", status.getReasonPhrase(),
                "message", message,
                "path", exchange.getRequest().getURI().getPath());
        try {
            byte[] json = objectMapper.writeValueAsBytes(body);
            DataBuffer buffer = response.bufferFactory().wrap(json);
            return response.writeWith(Mono.just(buffer));
        } catch (JsonProcessingException exception) {
            return Mono.error(exception);
        }
    }
}
