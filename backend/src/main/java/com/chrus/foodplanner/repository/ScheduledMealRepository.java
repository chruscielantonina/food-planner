package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.ScheduledMeal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ScheduledMealRepository extends JpaRepository<ScheduledMeal, UUID> {

    List<ScheduledMeal> findByUserIdAndScheduledDateOrderByCreatedAtAsc(UUID userId, LocalDate scheduledDate);

    List<ScheduledMeal> findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
            UUID userId, LocalDate startDate, LocalDate endDate);

    Optional<ScheduledMeal> findByIdAndUserId(UUID id, UUID userId);

    List<ScheduledMeal> findByBatchIdAndUserId(UUID batchId, UUID userId);
}