package com.foodrescue.offer.dto;

import com.foodrescue.offer.model.OfferStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

public record OfferResponse(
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
        OfferStatus status,
        Instant createdAt,
        Double distanceKm) {
}
