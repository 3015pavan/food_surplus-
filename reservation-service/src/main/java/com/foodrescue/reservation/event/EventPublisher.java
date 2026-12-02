package com.foodrescue.reservation.event;

public interface EventPublisher {

    void publish(String routingKey, String type, Object payload);
}
