package com.foodrescue.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 120) String city,
        @Size(max = 160) String restaurantName,
        @Size(max = 500) String address) {
}
