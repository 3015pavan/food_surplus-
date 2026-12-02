package com.foodrescue.notification.controller;

import com.foodrescue.notification.event.EventEnvelope;
import com.foodrescue.notification.event.NotificationEventHandler;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("local")
@RequestMapping("/api/notifications/internal/dev")
public class LocalEventController {

    private final NotificationEventHandler eventHandler;

    public LocalEventController(NotificationEventHandler eventHandler) {
        this.eventHandler = eventHandler;
    }

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void accept(@RequestBody EventEnvelope event) {
        eventHandler.handle(event);
    }
}
