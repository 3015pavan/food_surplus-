package com.foodrescue.notification.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.notification.model.ProcessedEvent;
import com.foodrescue.notification.model.Subscriber;
import com.foodrescue.notification.repository.ProcessedEventRepository;
import com.foodrescue.notification.repository.SubscriberRepository;
import com.foodrescue.notification.service.NotificationManager;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationEventHandler {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventHandler.class);

    private final ObjectMapper objectMapper;
    private final SubscriberRepository subscriberRepository;
    private final NotificationManager notificationManager;
    private final ProcessedEventRepository processedEventRepository;

    public NotificationEventHandler(
            ObjectMapper objectMapper,
            SubscriberRepository subscriberRepository,
            NotificationManager notificationManager,
            ProcessedEventRepository processedEventRepository) {
        this.objectMapper = objectMapper;
        this.subscriberRepository = subscriberRepository;
        this.notificationManager = notificationManager;
        this.processedEventRepository = processedEventRepository;
    }

    @Transactional
    public void handle(EventEnvelope envelope) {
        if (processedEventRepository.existsById(envelope.eventId())) {
            log.info("Skipped duplicate event eventId={}", envelope.eventId());
            return;
        }
        processedEventRepository.saveAndFlush(new ProcessedEvent(envelope.eventId()));
        log.info("Consumed event type={} eventId={}", envelope.type(), envelope.eventId());
        switch (envelope.type()) {
            case "UserRegistered" -> userRegistered(payload(envelope, UserRegisteredPayload.class));
            case "OfferCreated" -> offerCreated(payload(envelope, OfferCreatedPayload.class));
            case "ReservationConfirmed" -> reservationConfirmed(payload(envelope, ReservationConfirmedPayload.class));
            case "ReservationCancelled" -> reservationCancelled(payload(envelope, ReservationCancelledPayload.class));
            case "ReservationCollected" -> reservationCollected(payload(envelope, ReservationCollectedPayload.class));
            default -> throw new IllegalArgumentException("Unsupported notification event type: " + envelope.type());
        }
    }

    private void userRegistered(UserRegisteredPayload event) {
        Subscriber subscriber = subscriberRepository.findById(event.userId())
                .orElseGet(() -> new Subscriber(
                        event.userId(), event.email(), event.name(), event.role(), event.city()));
        subscriber.update(event.email(), event.name(), event.role(), event.city());
        subscriberRepository.save(subscriber);
    }

    private void offerCreated(OfferCreatedPayload event) {
        String title = "New surplus offer nearby";
        String message = event.restaurantName() + " posted " + event.title() + " in "
                + event.city() + " for " + event.discountedPrice() + ".";
        subscriberRepository.findAllByRoleIgnoreCaseAndCityIgnoreCase("CUSTOMER", event.city())
                .forEach(subscriber -> notificationManager.addNotification(
                        subscriber.getUserId(), subscriber.getEmail(), "OfferCreated", title, message));
    }

    private void reservationConfirmed(ReservationConfirmedPayload event) {
        String title = "Reservation confirmed";
        notificationManager.addNotification(
                event.customerId(),
                emailFor(event.customerId()),
                "ReservationConfirmed",
                title,
                "Your reservation for " + event.offerTitle() + " is confirmed. Pickup code: " + event.pickupCode());
        notificationManager.addNotification(
                event.restaurantId(),
                emailFor(event.restaurantId()),
                "ReservationConfirmed",
                title,
                event.customerName() + " reserved " + event.quantity() + " item(s). Pickup code: "
                        + event.pickupCode());
    }

    private void reservationCancelled(ReservationCancelledPayload event) {
        notificationManager.addNotification(
                event.restaurantId(),
                emailFor(event.restaurantId()),
                "ReservationCancelled",
                "Reservation cancelled",
                "A customer cancelled " + event.quantity() + " item(s) from offer " + event.offerId() + ".");
    }

    private void reservationCollected(ReservationCollectedPayload event) {
        notificationManager.addNotification(
                event.customerId(),
                emailFor(event.customerId()),
                "ReservationCollected",
                "Food collected",
                "Thanks for rescuing food! Your reservation from " + event.restaurantName() + " was collected.");
    }

    private String emailFor(UUID userId) {
        return subscriberRepository.findById(userId).map(Subscriber::getEmail).orElse(null);
    }

    private <T> T payload(EventEnvelope envelope, Class<T> type) {
        try {
            return objectMapper.treeToValue(envelope.payload(), type);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Event payload is invalid for " + envelope.type(), exception);
        }
    }
}
