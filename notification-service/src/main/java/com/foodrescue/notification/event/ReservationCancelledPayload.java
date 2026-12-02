package com.foodrescue.notification.event;

import java.util.UUID;

public record ReservationCancelledPayload(
        UUID reservationId,
        UUID offerId,
        UUID customerId,
        UUID restaurantId,
        int quantity) {
}
