package com.foodrescue.reservation.service;

import com.foodrescue.reservation.dto.ReservationResponse;
import com.foodrescue.reservation.model.Reservation;
import org.springframework.stereotype.Component;

@Component
public class ReservationMapper {

    public ReservationResponse toResponse(Reservation reservation) {
        return new ReservationResponse(
                reservation.getId(),
                reservation.getOfferId(),
                reservation.getCustomerId(),
                reservation.getCustomerName(),
                reservation.getRestaurantId(),
                reservation.getRestaurantName(),
                reservation.getOfferTitle(),
                reservation.getQuantity(),
                reservation.getTotalPrice(),
                reservation.getStatus(),
                reservation.getPickupCode(),
                reservation.getCreatedAt(),
                reservation.getUpdatedAt());
    }
}
