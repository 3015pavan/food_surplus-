package com.foodrescue.offer.service;

import com.foodrescue.offer.dto.OfferResponse;
import com.foodrescue.offer.exception.ApiException;
import com.foodrescue.offer.model.Offer;
import com.foodrescue.offer.model.OfferStatus;
import com.foodrescue.offer.repository.OfferRepository;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class OfferStockService {

    private static final int MAX_ATTEMPTS = 3;

    private final OfferRepository offerRepository;
    private final OfferMapper offerMapper;
    private final TransactionTemplate transactionTemplate;

    public OfferStockService(
            OfferRepository offerRepository,
            OfferMapper offerMapper,
            TransactionTemplate transactionTemplate) {
        this.offerRepository = offerRepository;
        this.offerMapper = offerMapper;
        this.transactionTemplate = transactionTemplate;
    }

    public OfferResponse decrement(UUID id, int quantity) {
        requirePositiveQuantity(quantity);
        return withOptimisticRetry(id, offer -> {
            if (offer.getStatus() != OfferStatus.ACTIVE) {
                throw new ApiException(HttpStatus.CONFLICT, "Offer is not active");
            }
            if (!offer.getPickupEnd().isAfter(LocalDateTime.now())) {
                throw new ApiException(HttpStatus.CONFLICT, "Offer pickup window has ended");
            }
            if (offer.getQuantityAvailable() < quantity) {
                throw new ApiException(HttpStatus.CONFLICT, "Insufficient offer stock");
            }
            offer.decrement(quantity);
        });
    }

    public OfferResponse increment(UUID id, int quantity) {
        requirePositiveQuantity(quantity);
        return withOptimisticRetry(id, offer -> offer.increment(quantity));
    }

    private OfferResponse withOptimisticRetry(UUID id, java.util.function.Consumer<Offer> mutation) {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                return transactionTemplate.execute(status -> {
                    Offer offer = offerRepository.findById(id)
                            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Offer not found"));
                    mutation.accept(offer);
                    return offerMapper.toResponse(offerRepository.saveAndFlush(offer));
                });
            } catch (OptimisticLockingFailureException exception) {
                if (attempt == MAX_ATTEMPTS) {
                    throw new ApiException(HttpStatus.CONFLICT, "Offer stock changed concurrently; please retry");
                }
            }
        }
        throw new IllegalStateException("Offer stock retry loop ended unexpectedly");
    }

    private void requirePositiveQuantity(int quantity) {
        if (quantity < 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Quantity must be greater than zero");
        }
    }
}
