package com.foodrescue.reservation.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!local")
public class RabbitEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitEventPublisher.class);
    private static final String EXCHANGE = "foodrescue.events";

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public RabbitEventPublisher(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publish(String routingKey, String type, Object payload) {
        EventEnvelope envelope = new EventEnvelope(
                UUID.randomUUID(),
                type,
                Instant.now(),
                objectMapper.valueToTree(payload));
        try {
            rabbitTemplate.convertAndSend(EXCHANGE, routingKey, envelope);
            log.info("Published event type={} routingKey={} eventId={}", type, routingKey, envelope.eventId());
        } catch (AmqpException exception) {
            log.warn("Failed to publish event type={} routingKey={}", type, routingKey, exception);
        }
    }
}
