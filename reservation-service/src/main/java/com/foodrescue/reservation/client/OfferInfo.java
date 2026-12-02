package com.foodrescue.reservation.client;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

public record OfferInfo(
        UUID id,
        UUID restaurantId,
        String restaurantName,
        String title,
        String description,
        BigDecimal originalPrice,
        BigDecimal discountedPrice,
        int quantityAvailable,
        LocalDateTime pickupStart,
        LocalDateTime pickupEnd,
        String city,
        double latitude,
        double longitude,
        String status,
        Instant createdAt,
        Double distanceKm) {
}
