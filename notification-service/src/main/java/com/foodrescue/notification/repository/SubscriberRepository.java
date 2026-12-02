package com.foodrescue.notification.repository;

import com.foodrescue.notification.model.Subscriber;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubscriberRepository extends JpaRepository<Subscriber, UUID> {

    List<Subscriber> findAllByRoleIgnoreCaseAndCityIgnoreCase(String role, String city);
}
