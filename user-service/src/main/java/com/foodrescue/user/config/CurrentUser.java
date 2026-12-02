package com.foodrescue.user.config;

import com.foodrescue.user.exception.ApiException;
import com.foodrescue.user.model.Role;
import java.util.UUID;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;

public final class CurrentUser {

    private CurrentUser() {
    }

    public static UUID requireId(HttpServletRequest request) {
        String rawId = request.getHeader("X-User-Id");
        if (rawId == null || rawId.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated user header is required");
        }
        try {
            return UUID.fromString(rawId);
        } catch (IllegalArgumentException exception) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated user header is invalid");
        }
    }

    public static void requireRole(HttpServletRequest request, Role expectedRole) {
        String role = request.getHeader("X-User-Role");
        if (role == null || role.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated user role is required");
        }
        if (!expectedRole.name().equals(role)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This operation requires the " + expectedRole + " role");
        }
    }
}
