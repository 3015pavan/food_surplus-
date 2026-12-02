package com.foodrescue.notification.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record OfferCreatedPayload(
        UUID offerId,
        UUID restaurantId,
        String restaurantName,
        String title,
        String city,
        BigDecimal discountedPrice,
        int quantityAvailable,
        LocalDateTime pickupStart,
        LocalDateTime pickupEnd) {
}
