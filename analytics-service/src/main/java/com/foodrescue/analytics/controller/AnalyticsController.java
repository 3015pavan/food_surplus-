package com.foodrescue.analytics.controller;

import com.foodrescue.analytics.config.CurrentUser;
import com.foodrescue.analytics.dto.AnalyticsSummaryResponse;
import com.foodrescue.analytics.dto.DailyStatsResponse;
import com.foodrescue.analytics.dto.RestaurantStatsResponse;
import com.foodrescue.analytics.service.AnalyticsQueryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsQueryService queryService;

    public AnalyticsController(AnalyticsQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping("/summary")
    public AnalyticsSummaryResponse summary(HttpServletRequest request) {
        CurrentUser.requireRole(request, "ADMIN");
        return queryService.summary();
    }

    @GetMapping("/top-restaurants")
    public List<RestaurantStatsResponse> topRestaurants(
            HttpServletRequest request,
            @RequestParam(defaultValue = "5") @Min(1) @Max(100) int limit) {
        CurrentUser.requireRole(request, "ADMIN");
        return queryService.topRestaurants(limit);
    }

    @GetMapping("/daily")
    public List<DailyStatsResponse> daily(
            HttpServletRequest request,
            @RequestParam(defaultValue = "7") @Min(1) @Max(365) int days) {
        CurrentUser.requireRole(request, "ADMIN");
        return queryService.daily(days);
    }

    @GetMapping("/restaurant/me")
    public RestaurantStatsResponse restaurantMe(HttpServletRequest request) {
        UUID restaurantId = CurrentUser.requireRole(request, "RESTAURANT");
        return queryService.restaurant(restaurantId);
    }
}
