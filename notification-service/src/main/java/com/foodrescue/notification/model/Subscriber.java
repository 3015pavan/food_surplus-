package com.foodrescue.notification.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "subscribers")
public class Subscriber {

    @Id
    private UUID userId;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 20)
    private String role;

    @Column(nullable = false, length = 120)
    private String city;

    @Column(nullable = false)
    private Instant updatedAt;

    protected Subscriber() {
    }

    public Subscriber(UUID userId, String email, String name, String role, String city) {
        this.userId = userId;
        update(email, name, role, city);
    }

    public void update(String email, String name, String role, String city) {
        this.email = email;
        this.name = name;
        this.role = role;
        this.city = city;
    }

    public void updateCity(String city) {
        this.city = city;
    }

    @PrePersist
    @PreUpdate
    void updateTimestamp() {
        updatedAt = Instant.now();
    }

    public UUID getUserId() {
        return userId;
    }

    public String getEmail() {
        return email;
    }

    public String getName() {
        return name;
    }

    public String getRole() {
        return role;
    }

    public String getCity() {
        return city;
    }
}
