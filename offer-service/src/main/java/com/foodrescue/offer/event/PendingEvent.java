package com.foodrescue.offer.event;

public record PendingEvent(String routingKey, String type, Object payload) {
}
