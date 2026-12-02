package com.foodrescue.analytics.dto;

import java.math.BigDecimal;

public record AnalyticsSummaryResponse(
        long offersCreated,
        long mealsReserved,
        long mealsCollected,
        long mealsCancelled,
        BigDecimal co2SavedKg) {
}
