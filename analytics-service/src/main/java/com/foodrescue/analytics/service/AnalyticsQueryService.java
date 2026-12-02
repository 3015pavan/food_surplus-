package com.foodrescue.analytics.service;

import com.foodrescue.analytics.dto.AnalyticsSummaryResponse;
import com.foodrescue.analytics.dto.DailyStatsResponse;
import com.foodrescue.analytics.dto.RestaurantStatsResponse;
import com.foodrescue.analytics.exception.ApiException;
import com.foodrescue.analytics.model.DailyStats;
import com.foodrescue.analytics.model.RestaurantStats;
import com.foodrescue.analytics.repository.DailyStatsRepository;
import com.foodrescue.analytics.repository.RestaurantStatsRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalyticsQueryService {

    private final RestaurantStatsRepository restaurantStatsRepository;
    private final DailyStatsRepository dailyStatsRepository;
    private final BigDecimal co2PerMealKg;

    public AnalyticsQueryService(
            RestaurantStatsRepository restaurantStatsRepository,
            DailyStatsRepository dailyStatsRepository,
            @org.springframework.beans.factory.annotation.Value("${app.analytics.co2-per-meal-kg}") BigDecimal co2PerMealKg) {
        this.restaurantStatsRepository = restaurantStatsRepository;
        this.dailyStatsRepository = dailyStatsRepository;
        this.co2PerMealKg = co2PerMealKg;
    }

    @Transactional(readOnly = true)
    public AnalyticsSummaryResponse summary() {
        List<DailyStats> daily = dailyStatsRepository.findAll();
        long offers = daily.stream().mapToLong(DailyStats::getOffersCreated).sum();
        long reserved = daily.stream().mapToLong(DailyStats::getMealsReserved).sum();
        long collected = daily.stream().mapToLong(DailyStats::getMealsCollected).sum();
        long cancelled = daily.stream().mapToLong(DailyStats::getMealsCancelled).sum();
        return new AnalyticsSummaryResponse(offers, reserved, collected, cancelled, co2(collected));
    }

    @Transactional(readOnly = true)
    public List<RestaurantStatsResponse> topRestaurants(int limit) {
        if (limit < 1 || limit > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "limit must be between 1 and 100");
        }
        return restaurantStatsRepository.findAllByOrderByMealsCollectedDesc(PageRequest.of(0, limit)).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DailyStatsResponse> daily(int days) {
        if (days < 1 || days > 365) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "days must be between 1 and 365");
        }
        LocalDate firstDate = LocalDate.now().minusDays(days - 1L);
        return dailyStatsRepository.findAllByDateGreaterThanEqualOrderByDateAsc(firstDate).stream()
                .map(stats -> new DailyStatsResponse(
                        stats.getDate(),
                        stats.getOffersCreated(),
                        stats.getMealsReserved(),
                        stats.getMealsCollected(),
                        stats.getMealsCancelled()))
                .toList();
    }

    @Transactional(readOnly = true)
    public RestaurantStatsResponse restaurant(UUID id) {
        RestaurantStats stats = restaurantStatsRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Restaurant statistics not found"));
        return toResponse(stats);
    }

    private RestaurantStatsResponse toResponse(RestaurantStats stats) {
        return new RestaurantStatsResponse(
                stats.getRestaurantId(),
                stats.getRestaurantName(),
                stats.getOffersCreated(),
                stats.getMealsReserved(),
                stats.getMealsCollected(),
                co2(stats.getMealsCollected()));
    }

    private BigDecimal co2(long mealsCollected) {
        return co2PerMealKg.multiply(BigDecimal.valueOf(mealsCollected));
    }
}
