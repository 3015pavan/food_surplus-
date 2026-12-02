package com.foodrescue.offer.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "offers")
public class Offer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID restaurantId;

    @Column(nullable = false, length = 160)
    private String restaurantName;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(length = 2000)
    private String description;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal originalPrice;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal discountedPrice;

    @Column(nullable = false)
    private int quantityAvailable;

    @Column(nullable = false)
    private LocalDateTime pickupStart;

    @Column(nullable = false)
    private LocalDateTime pickupEnd;

    @Column(nullable = false, length = 120)
    private String city;

    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OfferStatus status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    private long version;

    protected Offer() {
    }

    public Offer(
            UUID restaurantId,
            String restaurantName,
            String title,
            String description,
            BigDecimal originalPrice,
            BigDecimal discountedPrice,
            int quantityAvailable,
            LocalDateTime pickupStart,
            LocalDateTime pickupEnd,
            String city,
            double latitude,
            double longitude) {
        this.restaurantId = restaurantId;
        this.restaurantName = restaurantName;
        this.title = title;
        this.description = description;
        this.originalPrice = originalPrice;
        this.discountedPrice = discountedPrice;
        this.quantityAvailable = quantityAvailable;
        this.pickupStart = pickupStart;
        this.pickupEnd = pickupEnd;
        this.city = city;
        this.latitude = latitude;
        this.longitude = longitude;
        this.status = OfferStatus.ACTIVE;
    }

    @PrePersist
    void setCreatedAt() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public void update(
            String title,
            String description,
            BigDecimal originalPrice,
            BigDecimal discountedPrice,
            int quantityAvailable,
            LocalDateTime pickupStart,
            LocalDateTime pickupEnd,
            String city,
            double latitude,
            double longitude) {
        this.title = title;
        this.description = description;
        this.originalPrice = originalPrice;
        this.discountedPrice = discountedPrice;
        this.quantityAvailable = quantityAvailable;
        this.pickupStart = pickupStart;
        this.pickupEnd = pickupEnd;
        this.city = city;
        this.latitude = latitude;
        this.longitude = longitude;
        this.status = quantityAvailable == 0 ? OfferStatus.SOLD_OUT : OfferStatus.ACTIVE;
    }

    public void decrement(int quantity) {
        this.quantityAvailable -= quantity;
        if (this.quantityAvailable == 0) {
            this.status = OfferStatus.SOLD_OUT;
        }
    }

    public void increment(int quantity) {
        this.quantityAvailable += quantity;
        if (this.status == OfferStatus.SOLD_OUT && this.pickupEnd.isAfter(LocalDateTime.now())) {
            this.status = OfferStatus.ACTIVE;
        }
    }

    public void cancel() {
        this.status = OfferStatus.CANCELLED;
    }

    public void expire() {
        this.status = OfferStatus.EXPIRED;
    }

    public UUID getId() {
        return id;
    }

    public UUID getRestaurantId() {
        return restaurantId;
    }

    public String getRestaurantName() {
        return restaurantName;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getOriginalPrice() {
        return originalPrice;
    }

    public BigDecimal getDiscountedPrice() {
        return discountedPrice;
    }

    public int getQuantityAvailable() {
        return quantityAvailable;
    }

    public LocalDateTime getPickupStart() {
        return pickupStart;
    }

    public LocalDateTime getPickupEnd() {
        return pickupEnd;
    }

    public String getCity() {
        return city;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public OfferStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
