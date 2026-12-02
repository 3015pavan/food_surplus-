package com.foodrescue.notification.dto;

import java.util.UUID;

public record SubscriptionResponse(UUID userId, String city) {
}
