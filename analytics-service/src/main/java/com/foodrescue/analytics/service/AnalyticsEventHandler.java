package com.foodrescue.analytics.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.analytics.event.EventEnvelope;
import com.foodrescue.analytics.event.OfferCreatedPayload;
import com.foodrescue.analytics.event.ReservationCancelledPayload;
import com.foodrescue.analytics.event.ReservationCollectedPayload;
import com.foodrescue.analytics.event.ReservationConfirmedPayload;
import com.foodrescue.analytics.model.DailyStats;
import com.foodrescue.analytics.model.ProcessedEvent;
import com.foodrescue.analytics.model.RestaurantStats;
import com.foodrescue.analytics.repository.DailyStatsRepository;
import com.foodrescue.analytics.repository.ProcessedEventRepository;
import com.foodrescue.analytics.repository.RestaurantStatsRepository;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalyticsEventHandler {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsEventHandler.class);

    private final ObjectMapper objectMapper;
    private final RestaurantStatsRepository restaurantStatsRepository;
    private final DailyStatsRepository dailyStatsRepository;
    private final ProcessedEventRepository processedEventRepository;

    public AnalyticsEventHandler(
            ObjectMapper objectMapper,
            RestaurantStatsRepository restaurantStatsRepository,
            DailyStatsRepository dailyStatsRepository,
            ProcessedEventRepository processedEventRepository) {
        this.objectMapper = objectMapper;
        this.restaurantStatsRepository = restaurantStatsRepository;
        this.dailyStatsRepository = dailyStatsRepository;
        this.processedEventRepository = processedEventRepository;
    }

    @Transactional
    public boolean handle(EventEnvelope envelope) {
        if (processedEventRepository.existsById(envelope.eventId())) {
            log.info("Skipped duplicate event eventId={}", envelope.eventId());
            return false;
        }
        processedEventRepository.saveAndFlush(new ProcessedEvent(envelope.eventId()));
        LocalDate eventDate = envelope.occurredAt().atZone(ZoneOffset.UTC).toLocalDate();

        switch (envelope.type()) {
            case "OfferCreated" -> onOfferCreated(payload(envelope, OfferCreatedPayload.class), eventDate);
            case "ReservationConfirmed" -> onReservationConfirmed(
                    payload(envelope, ReservationConfirmedPayload.class), eventDate);
            case "ReservationCancelled" -> onReservationCancelled(
                    payload(envelope, ReservationCancelledPayload.class), eventDate);
            case "ReservationCollected" -> onReservationCollected(
                    payload(envelope, ReservationCollectedPayload.class), eventDate);
            default -> throw new IllegalArgumentException("Unsupported analytics event type: " + envelope.type());
        }
        log.info("Processed analytics event type={} eventId={}", envelope.type(), envelope.eventId());
        return true;
    }

    private void onOfferCreated(OfferCreatedPayload event, LocalDate date) {
        RestaurantStats restaurant = restaurant(event.restaurantId(), event.restaurantName());
        restaurant.addOffer(event.restaurantName());
        restaurantStatsRepository.save(restaurant);
        DailyStats daily = daily(date);
        daily.addOffers(1);
        dailyStatsRepository.save(daily);
    }

    private void onReservationConfirmed(ReservationConfirmedPayload event, LocalDate date) {
        RestaurantStats restaurant = restaurant(event.restaurantId(), event.restaurantName());
        restaurant.addReserved(event.quantity());
        restaurantStatsRepository.save(restaurant);
        DailyStats daily = daily(date);
        daily.addReserved(event.quantity());
        dailyStatsRepository.save(daily);
    }

    private void onReservationCancelled(ReservationCancelledPayload event, LocalDate date) {
        DailyStats daily = daily(date);
        daily.addCancelled(event.quantity());
        dailyStatsRepository.save(daily);
    }

    private void onReservationCollected(ReservationCollectedPayload event, LocalDate date) {
        RestaurantStats restaurant = restaurant(event.restaurantId(), event.restaurantName());
        restaurant.addCollected(event.quantity());
        restaurantStatsRepository.save(restaurant);
        DailyStats daily = daily(date);
        daily.addCollected(event.quantity());
        dailyStatsRepository.save(daily);
    }

    private RestaurantStats restaurant(UUID id, String name) {
        return restaurantStatsRepository.findById(id)
                .orElseGet(() -> new RestaurantStats(id, name));
    }

    private DailyStats daily(LocalDate date) {
        return dailyStatsRepository.findById(date).orElseGet(() -> new DailyStats(date));
    }

    private <T> T payload(EventEnvelope envelope, Class<T> type) {
        try {
            return objectMapper.treeToValue(envelope.payload(), type);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Event payload is invalid for " + envelope.type(), exception);
        }
    }
}
