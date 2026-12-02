package com.foodrescue.offer.repository;

import com.foodrescue.offer.model.Offer;
import com.foodrescue.offer.model.OfferStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfferRepository extends JpaRepository<Offer, UUID> {

    List<Offer> findAllByStatus(OfferStatus status);

    List<Offer> findAllByStatusAndCityIgnoreCase(OfferStatus status, String city);

    List<Offer> findAllByRestaurantIdOrderByCreatedAtDesc(UUID restaurantId);

    List<Offer> findAllByStatusAndPickupEndLessThanEqual(OfferStatus status, LocalDateTime pickupEnd);
}
