package com.foodrescue.reservation.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreateReservationRequest(
        @NotNull UUID offerId,
        @Min(1) int quantity) {
}
