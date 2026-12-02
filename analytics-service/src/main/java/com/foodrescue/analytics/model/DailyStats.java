package com.foodrescue.analytics.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "daily_stats")
public class DailyStats {

    @Id
    private LocalDate date;

    @Column(nullable = false)
    private long offersCreated;

    @Column(nullable = false)
    private long mealsReserved;

    @Column(nullable = false)
    private long mealsCollected;

    @Column(nullable = false)
    private long mealsCancelled;

    protected DailyStats() {
    }

    public DailyStats(LocalDate date) {
        this.date = date;
    }

    public void addOffers(long quantity) {
        offersCreated += quantity;
    }

    public void addReserved(long quantity) {
        mealsReserved += quantity;
    }

    public void addCollected(long quantity) {
        mealsCollected += quantity;
    }

    public void addCancelled(long quantity) {
        mealsCancelled += quantity;
    }

    public LocalDate getDate() {
        return date;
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

    public long getMealsCancelled() {
        return mealsCancelled;
    }
}
