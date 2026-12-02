package com.foodrescue.user.event;

import java.util.UUID;

public record UserRegisteredPayload(
        UUID userId,
        String name,
        String email,
        String role,
        String city) {
}
