package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.PantryDeduction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface PantryDeductionRepository extends JpaRepository<PantryDeduction, UUID> {

    List<PantryDeduction> findByScheduledMealId(UUID scheduledMealId);

    boolean existsByScheduledMealId(UUID scheduledMealId);

    List<PantryDeduction> findByScheduledMealIdIn(Collection<UUID> scheduledMealIds);
}
