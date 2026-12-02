package com.foodrescue.offer.config;

import com.foodrescue.offer.exception.ApiException;
import java.util.UUID;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;

public final class CurrentUser {

    private CurrentUser() {
    }

    public static UUID requireRestaurantId(HttpServletRequest request) {
        String role = request.getHeader("X-User-Role");
        if (role == null || role.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated user role is required");
        }
        if (!"RESTAURANT".equals(role)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This operation requires the RESTAURANT role");
        }
        String rawId = request.getHeader("X-User-Id");
        String name = request.getHeader("X-User-Name");
        if (rawId == null || rawId.isBlank() || name == null || name.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated user details are required");
        }
        try {
            return UUID.fromString(rawId);
        } catch (IllegalArgumentException exception) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated user id is invalid");
        }
    }

    public static String requireRestaurantName(HttpServletRequest request) {
        requireRestaurantId(request);
        return request.getHeader("X-User-Name");
    }
}
