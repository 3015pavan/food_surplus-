package com.foodrescue.reservation.event;

import java.util.UUID;

public record ReservationCancelledPayload(
        UUID reservationId,
        UUID offerId,
        UUID customerId,
        UUID restaurantId,
        int quantity) {
}
