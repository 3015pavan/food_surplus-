package com.foodrescue.reservation.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("!local")
public class RabbitMessagingConfiguration {

    @Bean
    TopicExchange foodRescueEventsExchange() {
        return new TopicExchange("foodrescue.events", true, false);
    }

    @Bean
    DirectExchange foodRescueDeadLetterExchange() {
        return new DirectExchange("foodrescue.dlx", true, false);
    }

    @Bean
    Queue foodRescueDeadLetterQueue() {
        return QueueBuilder.durable("foodrescue.dlq").build();
    }

    @Bean
    Binding foodRescueDeadLetterBinding(Queue foodRescueDeadLetterQueue, DirectExchange foodRescueDeadLetterExchange) {
        return BindingBuilder.bind(foodRescueDeadLetterQueue)
                .to(foodRescueDeadLetterExchange)
                .with("foodrescue.dlq");
    }

    @Bean
    Jackson2JsonMessageConverter jackson2JsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
