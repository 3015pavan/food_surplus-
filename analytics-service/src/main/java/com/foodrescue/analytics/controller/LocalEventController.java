package com.foodrescue.analytics.controller;

import com.foodrescue.analytics.event.EventEnvelope;
import com.foodrescue.analytics.service.AnalyticsEventHandler;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("local")
@RequestMapping("/api/analytics/internal/dev")
public class LocalEventController {

    private final AnalyticsEventHandler eventHandler;

    public LocalEventController(AnalyticsEventHandler eventHandler) {
        this.eventHandler = eventHandler;
    }

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void accept(@RequestBody EventEnvelope event) {
        eventHandler.handle(event);
    }
}
