package com.foodrescue.analytics.event;

import com.foodrescue.analytics.service.AnalyticsEventHandler;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!local")
public class RabbitEventListener {

    private final AnalyticsEventHandler eventHandler;

    public RabbitEventListener(AnalyticsEventHandler eventHandler) {
        this.eventHandler = eventHandler;
    }

    @RabbitListener(queues = "analytics.queue")
    public void consume(EventEnvelope envelope) {
        eventHandler.handle(envelope);
    }
}
