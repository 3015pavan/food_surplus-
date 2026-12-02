package com.foodrescue.analytics.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.analytics.event.EventEnvelope;
import com.foodrescue.analytics.repository.DailyStatsRepository;
import com.foodrescue.analytics.repository.ProcessedEventRepository;
import com.foodrescue.analytics.repository.RestaurantStatsRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AnalyticsEventHandlerTest {

    @Test
    void skipsAlreadyProcessedEventWithoutChangingStatistics() {
        ProcessedEventRepository processedEvents = mock(ProcessedEventRepository.class);
        RestaurantStatsRepository restaurantStats = mock(RestaurantStatsRepository.class);
        DailyStatsRepository dailyStats = mock(DailyStatsRepository.class);
        UUID eventId = UUID.randomUUID();
        when(processedEvents.existsById(eventId)).thenReturn(true);
        AnalyticsEventHandler handler = new AnalyticsEventHandler(
                new ObjectMapper(), restaurantStats, dailyStats, processedEvents);

        boolean processed = handler.handle(new EventEnvelope(
                eventId, "OfferCreated", Instant.now(), new ObjectMapper().createObjectNode()));

        assertFalse(processed);
        verifyNoInteractions(restaurantStats, dailyStats);
    }
}
