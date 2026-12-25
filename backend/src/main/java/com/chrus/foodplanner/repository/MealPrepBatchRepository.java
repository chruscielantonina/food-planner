package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.MealPrepBatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository interface for managing {@link MealPrepBatch} entities in the database.
 * It provides methods to retrieve all batches of a user or only those with servings left to assign.
 * All queries are limited to the batches of a specific user.
 */
public interface MealPrepBatchRepository extends JpaRepository<MealPrepBatch, UUID> {

    /**
     * Retrieves the user's batches with more remaining servings than the given number,
     * with the latest cooking date first. The value 0 returns all batches that still have servings to assign.
     *
     * @param userId       the unique identifier of the user
     * @param minRemaining the number of servings that must be exceeded
     * @return a list of matching batches
     */
    List<MealPrepBatch> findByUserIdAndRemainingServingsGreaterThanOrderByCookedDateDesc(
            UUID userId, double minRemaining);

    /**
     * Retrieves all batches of a user, with the latest cooking date first.
     *
     * @param userId the unique identifier of the user
     * @return a list of the user's batches
     */
    List<MealPrepBatch> findByUserIdOrderByCookedDateDesc(UUID userId);

    /**
     * Finds a batch only if it belongs to the given user.
     *
     * @param id     the unique identifier of the batch
     * @param userId the unique identifier of the user
     * @return an {@link Optional} containing the batch, or empty if it does not exist or belongs to another user
     */
    Optional<MealPrepBatch> findByIdAndUserId(UUID id, UUID userId);
}