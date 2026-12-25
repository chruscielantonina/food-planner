package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.ScheduledMeal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository interface for managing {@link ScheduledMeal} entities, which are the entries of the calendar and the diary.
 * It provides methods to retrieve entries for a day, a date range or a meal prep batch.
 * All queries are limited to the entries of a specific user.
 */
public interface ScheduledMealRepository extends JpaRepository<ScheduledMeal, UUID> {

    /**
     * Retrieves the user's entries for a single day, in the order in which they were added.
     *
     * @param userId        the unique identifier of the user
     * @param scheduledDate the day to retrieve
     * @return a list of entries for the given day
     */
    List<ScheduledMeal> findByUserIdAndScheduledDateOrderByCreatedAtAsc(UUID userId, LocalDate scheduledDate);

    /**
     * Retrieves the user's entries for a date range, sorted by date and then by the order in which they were added.
     *
     * @param userId    the unique identifier of the user
     * @param startDate the first day of the range (inclusive)
     * @param endDate   the last day of the range (inclusive)
     * @return a list of entries in the given range
     */
    List<ScheduledMeal> findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
            UUID userId, LocalDate startDate, LocalDate endDate);

    /**
     * Finds an entry only if it belongs to the given user.
     *
     * @param id     the unique identifier of the entry
     * @param userId the unique identifier of the user
     * @return an {@link Optional} containing the entry, or empty if it does not exist or belongs to another user
     */
    Optional<ScheduledMeal> findByIdAndUserId(UUID id, UUID userId);

    /**
     * Retrieves the user's entries that contain servings from a specific meal prep batch.
     *
     * @param batchId the unique identifier of the batch
     * @param userId  the unique identifier of the user
     * @return a list of entries linked to the batch
     */
    List<ScheduledMeal> findByBatchIdAndUserId(UUID batchId, UUID userId);
}