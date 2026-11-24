package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.MealPrepBatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MealPrepBatchRepository extends JpaRepository<MealPrepBatch, UUID> {

    List<MealPrepBatch> findByUserIdAndRemainingServingsGreaterThanOrderByCookedDateDesc(
            UUID userId, double minRemaining);

    List<MealPrepBatch> findByUserIdOrderByCookedDateDesc(UUID userId);

    Optional<MealPrepBatch> findByIdAndUserId(UUID id, UUID userId);
}