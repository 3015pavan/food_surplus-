package com.foodrescue.offer.service;

import com.foodrescue.offer.dto.OfferResponse;
import com.foodrescue.offer.model.Offer;
import org.springframework.stereotype.Component;

@Component
public class OfferMapper {

    public OfferResponse toResponse(Offer offer) {
        return toResponse(offer, null);
    }

    public OfferResponse toResponse(Offer offer, Double distanceKm) {
        return new OfferResponse(
                offer.getId(),
                offer.getRestaurantId(),
                offer.getRestaurantName(),
                offer.getTitle(),
                offer.getDescription(),
                offer.getOriginalPrice(),
                offer.getDiscountedPrice(),
                offer.getQuantityAvailable(),
                offer.getPickupStart(),
                offer.getPickupEnd(),
                offer.getCity(),
                offer.getLatitude(),
                offer.getLongitude(),
                offer.getStatus(),
                offer.getCreatedAt(),
                distanceKm);
    }
}
