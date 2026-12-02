package com.foodrescue.notification.event;

import java.math.BigDecimal;
import java.util.UUID;

public record ReservationConfirmedPayload(
        UUID reservationId,
        UUID offerId,
        String offerTitle,
        UUID customerId,
        String customerName,
        UUID restaurantId,
        String restaurantName,
        int quantity,
        BigDecimal totalPrice,
        String pickupCode) {
}
