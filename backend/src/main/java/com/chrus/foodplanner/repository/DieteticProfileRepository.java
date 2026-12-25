package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.DieteticProfile;
import com.chrus.foodplanner.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repository interface for managing {@link DieteticProfile} entities in the database.
 * Each user can have only one profile, so it is searched for by its owner.
 * Basic CRUD operations are provided by {@link JpaRepository}.
 */
public interface DieteticProfileRepository extends JpaRepository<DieteticProfile, UUID> {

    /**
     * Gets the dietetic profile belonging to the specified user.
     *
     * @param user the {@link User} whose profile is being searched for
     * @return an {@link Optional} containing the profile if it exists, or empty otherwise
     */
    Optional<DieteticProfile> findByUser(User user);

    /**
     * Checks if a dietetic profile already exists for the specified user.
     *
     * @param user the {@link User} to check
     * @return true if the user already has a dietetic profile, false otherwise
     */
    boolean existsByUser(User user);

    /**
     * Gets the dietetic profile belonging to the user with the given ID.
     *
     * @param userId the unique identifier of the user
     * @return an {@link Optional} containing the profile if it exists, or empty otherwise
     */
    Optional<DieteticProfile> findByUserId(UUID userId);
}
