package com.foodrescue.reservation.dto;

import com.foodrescue.reservation.model.ReservationStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ReservationResponse(
        UUID id,
        UUID offerId,
        UUID customerId,
        String customerName,
        UUID restaurantId,
        String restaurantName,
        String offerTitle,
        int quantity,
        BigDecimal totalPrice,
        ReservationStatus status,
        String pickupCode,
        Instant createdAt,
        Instant updatedAt) {
}
