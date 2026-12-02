package com.foodrescue.reservation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.foodrescue.reservation.client.OfferGateway;
import com.foodrescue.reservation.client.OfferInfo;
import com.foodrescue.reservation.dto.CreateReservationRequest;
import com.foodrescue.reservation.event.EventPublisher;
import com.foodrescue.reservation.exception.ApiException;
import com.foodrescue.reservation.model.Reservation;
import com.foodrescue.reservation.repository.ReservationRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

class ReservationServiceTest {

    private ReservationRepository reservationRepository;
    private OfferGateway offerGateway;
    private ReservationService reservationService;

    @BeforeEach
    void setUp() {
        reservationRepository = mock(ReservationRepository.class);
        offerGateway = mock(OfferGateway.class);
        TransactionTemplate transactionTemplate = mock(TransactionTemplate.class);
        when(transactionTemplate.execute(Mockito.<TransactionCallback<com.foodrescue.reservation.dto.ReservationResponse>>any()))
                .thenAnswer(invocation -> {
                    TransactionCallback<com.foodrescue.reservation.dto.ReservationResponse> callback =
                            invocation.getArgument(0);
                    return callback.doInTransaction(mock(TransactionStatus.class));
                });
        reservationService = new ReservationService(
                reservationRepository,
                new ReservationMapper(),
                offerGateway,
                transactionTemplate,
                mock(EventPublisher.class));
    }

    @Test
    void restoresOfferStockWhenReservationPersistenceFails() {
        UUID offerId = UUID.randomUUID();
        OfferInfo offer = new OfferInfo(
                offerId,
                UUID.randomUUID(),
                "Cafe",
                "Meal",
                "Surplus meal",
                new BigDecimal("10.00"),
                new BigDecimal("5.00"),
                3,
                LocalDateTime.now(),
                LocalDateTime.now().plusHours(1),
                "Pune",
                18.5,
                73.8,
                "ACTIVE",
                Instant.now(),
                null);
        when(offerGateway.getOffer(offerId)).thenReturn(offer);
        doNothing().when(offerGateway).decrement(offerId, 2);
        doNothing().when(offerGateway).increment(offerId, 2);
        doThrow(new DataIntegrityViolationException("database failure"))
                .when(reservationRepository).saveAndFlush(any(Reservation.class));

        ApiException exception = assertThrows(
                ApiException.class,
                () -> reservationService.create(
                        UUID.randomUUID(),
                        "Asha",
                        new CreateReservationRequest(offerId, 2)));

        assertEquals(500, exception.getStatus().value());
        verify(offerGateway).decrement(offerId, 2);
        verify(offerGateway).increment(offerId, 2);
    }
}
