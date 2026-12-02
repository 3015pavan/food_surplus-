package com.foodrescue.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GatewayRoutes {

    @Bean
    RouteLocator routes(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("user-service", route -> route.path("/api/auth/**", "/api/users/**")
                        .uri("lb://user-service"))
                .route("offer-service", route -> route.path("/api/offers/**")
                        .uri("lb://offer-service"))
                .route("reservation-service", route -> route.path("/api/reservations/**")
                        .uri("lb://reservation-service"))
                .route("notification-service", route -> route.path("/api/notifications/**")
                        .uri("lb://notification-service"))
                .route("analytics-service", route -> route.path("/api/analytics/**")
                        .uri("lb://analytics-service"))
                .build();
    }
}
