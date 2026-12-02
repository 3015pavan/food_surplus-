package com.foodrescue.user.event;

public record PendingEvent(String routingKey, String type, Object payload) {
}
