package com.foodrescue.analytics.repository;

import com.foodrescue.analytics.model.RestaurantStats;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RestaurantStatsRepository extends JpaRepository<RestaurantStats, UUID> {

    List<RestaurantStats> findAllByOrderByMealsCollectedDesc(Pageable pageable);
}
