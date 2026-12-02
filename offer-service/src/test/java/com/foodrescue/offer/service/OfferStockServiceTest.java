package com.foodrescue.offer.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.foodrescue.offer.dto.OfferResponse;
import com.foodrescue.offer.exception.ApiException;
import com.foodrescue.offer.model.Offer;
import com.foodrescue.offer.model.OfferStatus;
import com.foodrescue.offer.repository.OfferRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

class OfferStockServiceTest {

    private OfferRepository offerRepository;
    private TransactionTemplate transactionTemplate;
    private OfferStockService stockService;

    @BeforeEach
    void setUp() {
        offerRepository = mock(OfferRepository.class);
        transactionTemplate = mock(TransactionTemplate.class);
        when(transactionTemplate.execute(Mockito.<TransactionCallback<OfferResponse>>any()))
                .thenAnswer(invocation -> {
                    TransactionCallback<OfferResponse> callback = invocation.getArgument(0);
                    return callback.doInTransaction(mock(TransactionStatus.class));
                });
        stockService = new OfferStockService(offerRepository, new OfferMapper(), transactionTemplate);
        when(offerRepository.saveAndFlush(any(Offer.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void decrementCanSellOutAndIncrementCanRestoreActiveStock() {
        UUID offerId = UUID.randomUUID();
        Offer offer = offer(offerId, 2, LocalDateTime.now().plusHours(1));
        when(offerRepository.findById(offerId)).thenReturn(Optional.of(offer));

        stockService.decrement(offerId, 2);
        assertEquals(0, offer.getQuantityAvailable());
        assertEquals(OfferStatus.SOLD_OUT, offer.getStatus());

        stockService.increment(offerId, 1);
        assertEquals(1, offer.getQuantityAvailable());
        assertEquals(OfferStatus.ACTIVE, offer.getStatus());
    }

    @Test
    void decrementRejectsInsufficientAndExpiredStock() {
        UUID offerId = UUID.randomUUID();
        Offer offer = offer(offerId, 1, LocalDateTime.now().minusMinutes(1));
        when(offerRepository.findById(offerId)).thenReturn(Optional.of(offer));

        ApiException expired = assertThrows(ApiException.class, () -> stockService.decrement(offerId, 1));
        assertEquals(409, expired.getStatus().value());
        assertEquals(1, offer.getQuantityAvailable());

        offer = offer(offerId, 1, LocalDateTime.now().plusHours(1));
        Offer availableOffer = offer;
        when(offerRepository.findById(offerId)).thenReturn(Optional.of(availableOffer));
        ApiException insufficient = assertThrows(ApiException.class, () -> stockService.decrement(offerId, 2));
        assertEquals(409, insufficient.getStatus().value());
        assertEquals(1, availableOffer.getQuantityAvailable());
    }

    private Offer offer(UUID id, int quantity, LocalDateTime pickupEnd) {
        Offer offer = new Offer(
                UUID.randomUUID(),
                "Cafe",
                "Meal",
                null,
                new BigDecimal("10.00"),
                new BigDecimal("5.00"),
                quantity,
                pickupEnd.minusHours(1),
                pickupEnd,
                "Pune",
                18.5,
                73.8);
        org.springframework.test.util.ReflectionTestUtils.setField(offer, "id", id);
        return offer;
    }
}
