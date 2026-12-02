package com.foodrescue.reservation.service;

import com.foodrescue.reservation.client.OfferGateway;
import com.foodrescue.reservation.client.OfferInfo;
import com.foodrescue.reservation.dto.CollectRequest;
import com.foodrescue.reservation.dto.CreateReservationRequest;
import com.foodrescue.reservation.dto.ReservationResponse;
import com.foodrescue.reservation.event.EventPublisher;
import com.foodrescue.reservation.event.ReservationCancelledPayload;
import com.foodrescue.reservation.event.ReservationCollectedPayload;
import com.foodrescue.reservation.event.ReservationConfirmedPayload;
import com.foodrescue.reservation.exception.ApiException;
import com.foodrescue.reservation.model.Reservation;
import com.foodrescue.reservation.model.ReservationStatus;
import com.foodrescue.reservation.repository.ReservationRepository;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ReservationService {

    private static final Logger log = LoggerFactory.getLogger(ReservationService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String UNAVAILABLE_MESSAGE =
            "Offer service temporarily unavailable, please try again";

    private final ReservationRepository reservationRepository;
    private final ReservationMapper reservationMapper;
    private final OfferGateway offerGateway;
    private final TransactionTemplate transactionTemplate;
    private final EventPublisher eventPublisher;

    public ReservationService(
            ReservationRepository reservationRepository,
            ReservationMapper reservationMapper,
            OfferGateway offerGateway,
            TransactionTemplate transactionTemplate,
            EventPublisher eventPublisher) {
        this.reservationRepository = reservationRepository;
        this.reservationMapper = reservationMapper;
        this.offerGateway = offerGateway;
        this.transactionTemplate = transactionTemplate;
        this.eventPublisher = eventPublisher;
    }

    public ReservationResponse create(
            UUID customerId,
            String customerName,
            CreateReservationRequest request) {
        if (request.quantity() < 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Quantity must be greater than zero");
        }
        OfferInfo offer = offerGateway.getOffer(request.offerId());
        if (!"ACTIVE".equals(offer.status())) {
            throw new ApiException(HttpStatus.CONFLICT, "Offer is not active");
        }
        if (offer.quantityAvailable() < request.quantity()) {
            throw new ApiException(HttpStatus.CONFLICT, "Insufficient offer stock");
        }
        offerGateway.decrement(offer.id(), request.quantity());

        BigDecimal totalPrice = offer.discountedPrice().multiply(BigDecimal.valueOf(request.quantity()));
        Reservation reservation = new Reservation(
                offer.id(),
                customerId,
                customerName,
                offer.restaurantId(),
                offer.restaurantName(),
                offer.title(),
                request.quantity(),
                totalPrice,
                pickupCode());
        ReservationResponse saved;
        try {
            saved = transactionTemplate.execute(status ->
                    reservationMapper.toResponse(reservationRepository.saveAndFlush(reservation)));
        } catch (DataAccessException | TransactionException exception) {
            log.error("Failed to persist reservation for offer {}; restoring stock", offer.id(), exception);
            compensateStock(offer.id(), request.quantity(), exception);
            throw new ApiException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Reservation could not be saved; offer stock was restored",
                    exception);
        }
        eventPublisher.publish(
                "reservation.confirmed",
                "ReservationConfirmed",
                new ReservationConfirmedPayload(
                        saved.id(),
                        saved.offerId(),
                        saved.offerTitle(),
                        saved.customerId(),
                        saved.customerName(),
                        saved.restaurantId(),
                        saved.restaurantName(),
                        saved.quantity(),
                        saved.totalPrice(),
                        saved.pickupCode()));
        return saved;
    }

    public List<ReservationResponse> mine(UUID customerId) {
        return reservationRepository.findAllByCustomerIdOrderByCreatedAtDesc(customerId).stream()
                .map(reservationMapper::toResponse)
                .toList();
    }

    public List<ReservationResponse> forRestaurant(UUID restaurantId) {
        return reservationRepository.findAllByRestaurantIdOrderByCreatedAtDesc(restaurantId).stream()
                .map(reservationMapper::toResponse)
                .toList();
    }

    public ReservationResponse cancel(UUID reservationId, UUID customerId) {
        AtomicReference<StockAdjustment> restoredStock = new AtomicReference<>();
        ReservationResponse cancelled;
        try {
            cancelled = transactionTemplate.execute(status -> {
                Reservation reservation = reservationRepository.findByIdForUpdate(reservationId)
                        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Reservation not found"));
                if (!reservation.getCustomerId().equals(customerId)) {
                    throw new ApiException(HttpStatus.FORBIDDEN, "You do not own this reservation");
                }
                if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
                    throw new ApiException(HttpStatus.CONFLICT, "Only confirmed reservations can be cancelled");
                }
                offerGateway.increment(reservation.getOfferId(), reservation.getQuantity());
                restoredStock.set(new StockAdjustment(reservation.getOfferId(), reservation.getQuantity()));
                reservation.cancel();
                return reservationMapper.toResponse(reservationRepository.saveAndFlush(reservation));
            });
        } catch (RuntimeException exception) {
            StockAdjustment adjustment = restoredStock.get();
            if (adjustment == null) {
                throw exception;
            }
            try {
                offerGateway.decrement(adjustment.offerId(), adjustment.quantity());
            } catch (RuntimeException compensationFailure) {
                exception.addSuppressed(compensationFailure);
                log.error("Reservation cancellation failed and stock compensation also failed", exception);
                throw new ApiException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Cancellation could not be saved and stock compensation failed",
                        exception);
            }
            log.error("Reservation cancellation failed; restored stock was rolled back", exception);
            throw new ApiException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Cancellation could not be saved; restored stock was rolled back",
                    exception);
        }
        eventPublisher.publish(
                "reservation.cancelled",
                "ReservationCancelled",
                new ReservationCancelledPayload(
                        cancelled.id(),
                        cancelled.offerId(),
                        cancelled.customerId(),
                        cancelled.restaurantId(),
                        cancelled.quantity()));
        return cancelled;
    }

    public ReservationResponse collect(
            UUID reservationId,
            UUID restaurantId,
            CollectRequest request) {
        ReservationResponse collected = transactionTemplate.execute(status -> {
            Reservation reservation = reservationRepository.findByIdForUpdate(reservationId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Reservation not found"));
            if (!reservation.getRestaurantId().equals(restaurantId)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "You do not own this reservation");
            }
            if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
                throw new ApiException(HttpStatus.CONFLICT, "Only confirmed reservations can be collected");
            }
            if (!reservation.getPickupCode().equals(request.pickupCode())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Pickup code is incorrect");
            }
            reservation.collect();
            return reservationMapper.toResponse(reservationRepository.saveAndFlush(reservation));
        });
        eventPublisher.publish(
                "reservation.collected",
                "ReservationCollected",
                new ReservationCollectedPayload(
                        collected.id(),
                        collected.offerId(),
                        collected.customerId(),
                        collected.restaurantId(),
                        collected.restaurantName(),
                        collected.quantity()));
        return collected;
    }

    private void compensateStock(UUID offerId, int quantity, RuntimeException originalFailure) {
        try {
            offerGateway.increment(offerId, quantity);
        } catch (RuntimeException compensationFailure) {
            originalFailure.addSuppressed(compensationFailure);
            log.error("Offer stock compensation failed for offer {}", offerId, compensationFailure);
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Reservation could not be saved and offer stock compensation failed",
                    originalFailure);
        }
    }

    private String pickupCode() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }

    private record StockAdjustment(UUID offerId, int quantity) {
    }
}
