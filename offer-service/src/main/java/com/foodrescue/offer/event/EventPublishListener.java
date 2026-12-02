package com.foodrescue.offer.event;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class EventPublishListener {

    private final EventPublisher eventPublisher;

    public EventPublishListener(EventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publishAfterCommit(PendingEvent event) {
        eventPublisher.publish(event.routingKey(), event.type(), event.payload());
    }
}
