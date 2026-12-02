package com.foodrescue.gateway.security;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

class JwtGlobalFilterTest {

    @Test
    void stripsClientSuppliedIdentityHeadersOnPublicRoutes() {
        JwtGlobalFilter filter = new JwtGlobalFilter(
                "food-rescue-test-secret-with-at-least-32-bytes",
                new ObjectMapper());
        ServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/offers")
                        .header("X-User-Id", "spoofed-id")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Name", "spoofed-name")
                        .build());
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = next -> {
            forwarded.set(next);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertNotNull(forwarded.get());
        assertNull(forwarded.get().getRequest().getHeaders().getFirst("X-User-Id"));
        assertNull(forwarded.get().getRequest().getHeaders().getFirst("X-User-Role"));
        assertNull(forwarded.get().getRequest().getHeaders().getFirst("X-User-Name"));
    }
}
