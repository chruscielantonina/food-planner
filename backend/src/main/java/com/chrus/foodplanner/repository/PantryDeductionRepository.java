package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.PantryDeduction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Repository interface for managing {@link PantryDeduction} records.
 * They store the products taken from the pantry for meals in the diary.
 * The records are used to avoid subtracting the same meal twice and to return the products to the pantry.
 */
public interface PantryDeductionRepository extends JpaRepository<PantryDeduction, UUID> {

    /**
     * Retrieves all products taken from the pantry for a specific entry.
     *
     * @param scheduledMealId the unique identifier of the schedule entry
     * @return a list of deductions made for the entry
     */
    List<PantryDeduction> findByScheduledMealId(UUID scheduledMealId);

    /**
     * Checks whether any products have already been taken from the pantry for a specific entry.
     *
     * @param scheduledMealId the unique identifier of the schedule entry
     * @return true if at least one deduction exists, false otherwise
     */
    boolean existsByScheduledMealId(UUID scheduledMealId);

    /**
     * Retrieves all products taken from the pantry for several entries at once.
     *
     * @param scheduledMealIds the unique identifiers of the schedule entries
     * @return a list of deductions made for the given entries
     */
    List<PantryDeduction> findByScheduledMealIdIn(Collection<UUID> scheduledMealIds);
}
