package com.foodrescue.analytics.dto;

import java.time.LocalDate;

public record DailyStatsResponse(
        LocalDate date,
        long offersCreated,
        long mealsReserved,
        long mealsCollected,
        long mealsCancelled) {
}
