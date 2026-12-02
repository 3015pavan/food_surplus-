package com.foodrescue.notification.event;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.notification.repository.ProcessedEventRepository;
import com.foodrescue.notification.repository.SubscriberRepository;
import com.foodrescue.notification.service.NotificationManager;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NotificationEventHandlerTest {

    @Test
    void skipsDuplicateEventWithoutCreatingNotifications() {
        ProcessedEventRepository processedEvents = mock(ProcessedEventRepository.class);
        SubscriberRepository subscribers = mock(SubscriberRepository.class);
        NotificationManager notificationManager = mock(NotificationManager.class);
        ObjectMapper objectMapper = new ObjectMapper();
        UUID eventId = UUID.randomUUID();
        when(processedEvents.existsById(eventId)).thenReturn(true);
        NotificationEventHandler handler = new NotificationEventHandler(
                objectMapper, subscribers, notificationManager, processedEvents);

        handler.handle(new EventEnvelope(
                eventId, "OfferCreated", Instant.now(), objectMapper.createObjectNode()));

        verify(processedEvents).existsById(eventId);
        verifyNoInteractions(subscribers, notificationManager);
    }
}
