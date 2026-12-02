package com.foodrescue.user.event;

public interface EventPublisher {

    void publish(String routingKey, String type, Object payload);
}
