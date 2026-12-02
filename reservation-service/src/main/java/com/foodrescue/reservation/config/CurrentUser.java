package com.foodrescue.reservation.config;

import com.foodrescue.reservation.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.HttpStatus;

public final class CurrentUser {

    private CurrentUser() {
    }

    public static Actor requireActor(HttpServletRequest request, String expectedRole) {
        String role = request.getHeader("X-User-Role");
        if (role == null || role.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated user role is required");
        }
        if (!expectedRole.equals(role)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This operation requires the " + expectedRole + " role");
        }
        String rawId = request.getHeader("X-User-Id");
        String name = request.getHeader("X-User-Name");
        if (rawId == null || rawId.isBlank() || name == null || name.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated user details are required");
        }
        try {
            return new Actor(UUID.fromString(rawId), name);
        } catch (IllegalArgumentException exception) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated user id is invalid");
        }
    }

    public record Actor(UUID id, String name) {
    }
}
