package com.foodrescue.notification.controller;

import com.foodrescue.notification.config.CurrentUser;
import com.foodrescue.notification.dto.NotificationResponse;
import com.foodrescue.notification.dto.SubscriptionRequest;
import com.foodrescue.notification.dto.SubscriptionResponse;
import com.foodrescue.notification.service.NotificationManager;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationManager notificationManager;

    public NotificationController(NotificationManager notificationManager) {
        this.notificationManager = notificationManager;
    }

    @GetMapping("/mine")
    public Page<NotificationResponse> mine(
            HttpServletRequest request,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return notificationManager.mine(
                CurrentUser.requireId(request),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @PostMapping("/{id}/read")
    public NotificationResponse markRead(@PathVariable UUID id, HttpServletRequest request) {
        return notificationManager.markRead(CurrentUser.requireId(request), id);
    }

    @PutMapping("/subscription")
    public SubscriptionResponse updateSubscription(
            HttpServletRequest request,
            @Valid @RequestBody SubscriptionRequest subscription) {
        return notificationManager.updateCity(CurrentUser.requireId(request), subscription.city());
    }
}
