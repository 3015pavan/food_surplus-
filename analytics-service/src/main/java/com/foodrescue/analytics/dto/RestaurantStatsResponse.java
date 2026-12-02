package com.foodrescue.analytics.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record RestaurantStatsResponse(
        UUID restaurantId,
        String restaurantName,
        long offersCreated,
        long mealsReserved,
        long mealsCollected,
        BigDecimal co2SavedKg) {
}
