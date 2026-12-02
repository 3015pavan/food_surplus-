package com.foodrescue.user.dto;

import com.foodrescue.user.model.Role;
import java.time.Instant;
import java.util.UUID;

public record UserSummary(
        UUID id,
        String name,
        String email,
        Role role,
        String city,
        String restaurantName,
        String address,
        Instant createdAt) {
}
