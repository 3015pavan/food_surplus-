package com.foodrescue.analytics.config;

import com.foodrescue.analytics.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.HttpStatus;

public final class CurrentUser {

    private CurrentUser() {
    }

    public static UUID requireRole(HttpServletRequest request, String expectedRole) {
        String role = request.getHeader("X-User-Role");
        if (role == null || role.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated user role is required");
        }
        if (!expectedRole.equals(role)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This operation requires the " + expectedRole + " role");
        }
        String rawId = request.getHeader("X-User-Id");
        if (rawId == null || rawId.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated user id is required");
        }
        try {
            return UUID.fromString(rawId);
        } catch (IllegalArgumentException exception) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated user id is invalid");
        }
    }
}
