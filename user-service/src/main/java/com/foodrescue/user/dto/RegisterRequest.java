package com.foodrescue.user.dto;

import com.foodrescue.user.model.Role;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotNull Role role,
        @NotBlank @Size(max = 120) String city,
        @Size(max = 160) String restaurantName,
        @Size(max = 500) String address) {

    @AssertTrue(message = "restaurantName is required for RESTAURANT accounts")
    public boolean isRestaurantNameValid() {
        return role != Role.RESTAURANT || (restaurantName != null && !restaurantName.isBlank());
    }
}
