package com.foodrescue.reservation.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.foodrescue.reservation.exception.ApiException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OfferClientFallbackFactoryTest {

    @Test
    void unavailableOfferClientReturnsClean503() {
        OfferClient fallback = new OfferClientFallbackFactory().create(new IllegalStateException("offline"));

        ApiException exception = assertThrows(
                ApiException.class,
                () -> fallback.decrement(UUID.randomUUID(), 1));

        assertEquals(503, exception.getStatus().value());
        assertEquals("Offer service temporarily unavailable, please try again", exception.getMessage());
    }
}
