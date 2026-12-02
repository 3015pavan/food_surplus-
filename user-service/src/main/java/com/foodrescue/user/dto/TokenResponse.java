package com.foodrescue.user.dto;

public record TokenResponse(
        String token,
        String tokenType,
        long expiresIn,
        UserSummary user) {
}
