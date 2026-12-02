package com.foodrescue.notification.event;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!local")
public class RabbitEventListener {

    private final NotificationEventHandler eventHandler;

    public RabbitEventListener(NotificationEventHandler eventHandler) {
        this.eventHandler = eventHandler;
    }

    @RabbitListener(queues = "notification.queue")
    public void consume(EventEnvelope envelope) {
        eventHandler.handle(envelope);
    }
}
