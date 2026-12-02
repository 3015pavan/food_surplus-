package com.foodrescue.reservation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CollectRequest(
        @NotBlank @Pattern(regexp = "\\d{6}", message = "pickupCode must contain exactly six digits")
        String pickupCode) {
}
