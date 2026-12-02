package com.foodrescue.offer.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OfferRequest(
        @NotBlank @Size(max = 160) String title,
        @Size(max = 2000) String description,
        @NotNull @DecimalMin("0.01") BigDecimal originalPrice,
        @NotNull @DecimalMin("0.01") BigDecimal discountedPrice,
        @Min(1) int quantityAvailable,
        @NotNull LocalDateTime pickupStart,
        @NotNull LocalDateTime pickupEnd,
        @NotBlank @Size(max = 120) String city,
        @DecimalMin("-90.0") @DecimalMax("90.0") double latitude,
        @DecimalMin("-180.0") @DecimalMax("180.0") double longitude) {

    @AssertTrue(message = "discountedPrice must be less than originalPrice")
    public boolean isDiscountValid() {
        return originalPrice == null || discountedPrice == null
                || discountedPrice.compareTo(originalPrice) < 0;
    }

    @AssertTrue(message = "pickupEnd must be after pickupStart")
    public boolean isPickupWindowValid() {
        return pickupStart == null || pickupEnd == null || pickupEnd.isAfter(pickupStart);
    }
}
