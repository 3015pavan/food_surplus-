package com.foodrescue.reservation.client;

import com.foodrescue.reservation.exception.ApiException;
import feign.FeignException;
import feign.RetryableException;
import java.util.UUID;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class OfferClientFallbackFactory implements FallbackFactory<OfferClient> {

    private static final String UNAVAILABLE_MESSAGE =
            "Offer service temporarily unavailable, please try again";

    @Override
    public OfferClient create(Throwable cause) {
        return new OfferClient() {
            @Override
            public OfferInfo getOffer(UUID id) {
                if (cause instanceof RetryableException retryableException) {
                    throw retryableException;
                }
                throw mapFailure(cause);
            }

            @Override
            public OfferInfo decrement(UUID id, int quantity) {
                throw mapFailure(cause);
            }

            @Override
            public OfferInfo increment(UUID id, int quantity) {
                throw mapFailure(cause);
            }
        };
    }

    private RuntimeException mapFailure(Throwable cause) {
        if (cause instanceof FeignException feignException) {
            if (feignException.status() == 404) {
                return new ApiException(HttpStatus.NOT_FOUND, "Offer not found", cause);
            }
            if (feignException.status() == 409) {
                return new ApiException(HttpStatus.CONFLICT, "Offer stock or status conflict", cause);
            }
        }
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, UNAVAILABLE_MESSAGE, cause);
    }
}
