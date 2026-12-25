package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.model.UserExclusion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Repository interface for managing user dietary exclusions.
 * Allows tracking which ingredients or tags a user has excluded from their diet.
 * The exclusions are used when meals are filtered, planned and recommended.
 */
@Repository
public interface UserExclusionRepository extends JpaRepository<UserExclusion, UUID> {

    /**
     * Retrieves all dietary exclusions defined by a specific user.
     *
     * @param user the user whose exclusions are being fetched
     * @return a list of {@link UserExclusion} entities belonging to the user
     */
    List<UserExclusion> findAllByUser(User user);

    /**
     * Checks if a specific user has already excluded a given ingredient.
     * Used to prevent duplicate ingredient exclusions.
     *
     * @param user the user to check
     * @param ingredientId the UUID of the ingredient
     * @return true if the exclusion exists, false otherwise
     */
    boolean existsByUserAndIngredientId(User user, UUID ingredientId);

    /**
     * Checks if a specific user has already excluded a given tag.
     * Used to prevent duplicate tag exclusions.
     *
     * @param user the user to check
     * @param tagId the UUID of the tag
     * @return true if the exclusion exists, false otherwise
     */
    boolean existsByUserAndTagId(User user, UUID tagId);

    /**
     * Retrieves all dietary exclusions of the user with the given ID.
     *
     * @param userId the unique identifier of the user
     * @return a list of {@link UserExclusion} entities belonging to the user
     */
    List<UserExclusion> findByUserId(UUID userId);
}
