package com.foodrescue.reservation.client;

import com.foodrescue.reservation.exception.ApiException;
import io.github.resilience4j.retry.annotation.Retry;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class OfferGateway {

    private static final String UNAVAILABLE_MESSAGE =
            "Offer service temporarily unavailable, please try again";

    private final OfferClient offerClient;

    public OfferGateway(OfferClient offerClient) {
        this.offerClient = offerClient;
    }

    @Retry(name = "offerGet", fallbackMethod = "getOfferFallback")
    public OfferInfo getOffer(UUID id) {
        return offerClient.getOffer(id);
    }

    public void decrement(UUID id, int quantity) {
        offerClient.decrement(id, quantity);
    }

    public void increment(UUID id, int quantity) {
        offerClient.increment(id, quantity);
    }

    private OfferInfo getOfferFallback(UUID id, Throwable cause) {
        if (cause instanceof ApiException apiException) {
            throw apiException;
        }
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, UNAVAILABLE_MESSAGE, cause);
    }
}
