package com.foodrescue.analytics.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.UUID;

@Entity
@Table(name = "restaurant_stats")
public class RestaurantStats {

    @Id
    private UUID restaurantId;

    @Column(nullable = false, length = 160)
    private String restaurantName;

    @Column(nullable = false)
    private long offersCreated;

    @Column(nullable = false)
    private long mealsReserved;

    @Column(nullable = false)
    private long mealsCollected;

    @Version
    private long version;

    protected RestaurantStats() {
    }

    public RestaurantStats(UUID restaurantId, String restaurantName) {
        this.restaurantId = restaurantId;
        this.restaurantName = restaurantName;
    }

    public void addOffer(String name) {
        restaurantName = name;
        offersCreated++;
    }

    public void addReserved(long quantity) {
        mealsReserved += quantity;
    }

    public void addCollected(long quantity) {
        mealsCollected += quantity;
    }

    public UUID getRestaurantId() {
        return restaurantId;
    }

    public String getRestaurantName() {
        return restaurantName;
    }

    public long getOffersCreated() {
        return offersCreated;
    }

    public long getMealsReserved() {
        return mealsReserved;
    }

    public long getMealsCollected() {
        return mealsCollected;
    }
}
