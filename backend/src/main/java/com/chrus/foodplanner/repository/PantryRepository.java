package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.Pantry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repository interface for managing {@link Pantry} entities in the database.
 * Each user has at most one pantry, so it can be found directly by the user's ID.
 * The products stored in the pantry are handled by {@link PantryItemRepository}.
 */
public interface PantryRepository extends JpaRepository<Pantry, UUID> {

    /**
     * Finds the pantry of a specific user.
     *
     * @param userId the unique identifier of the user
     * @return an {@link Optional} containing the pantry, or empty if it has not been created yet
     */
    Optional<Pantry> findByUserId(UUID userId);
}
