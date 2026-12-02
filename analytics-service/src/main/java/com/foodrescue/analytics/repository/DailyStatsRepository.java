package com.foodrescue.analytics.repository;

import com.foodrescue.analytics.model.DailyStats;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DailyStatsRepository extends JpaRepository<DailyStats, LocalDate> {

    List<DailyStats> findAllByDateGreaterThanEqualOrderByDateAsc(LocalDate startDate);
}
