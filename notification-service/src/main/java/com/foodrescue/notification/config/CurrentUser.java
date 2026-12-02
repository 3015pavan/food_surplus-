package com.foodrescue.notification.config;

import com.foodrescue.notification.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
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
}
