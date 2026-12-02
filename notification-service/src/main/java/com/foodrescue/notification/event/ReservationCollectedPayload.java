package com.foodrescue.notification.event;

import java.util.UUID;

public record ReservationCollectedPayload(
        UUID reservationId,
        UUID offerId,
        UUID customerId,
        UUID restaurantId,
        String restaurantName,
        int quantity) {
}
