package com.foodrescue.offer.event;

public interface EventPublisher {

    void publish(String routingKey, String type, Object payload);
}
