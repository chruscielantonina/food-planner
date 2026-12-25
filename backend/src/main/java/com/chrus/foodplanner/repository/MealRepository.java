package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.Meal;
import com.chrus.foodplanner.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Repository interface for managing {@link Meal} entities in the database.
 * It provides methods to retrieve and search meals available to a user, that is, public ones and the user's own.
 * It also contains update queries that prepare the data before a meal or a user account is deleted.
 */
@Repository
public interface MealRepository extends JpaRepository<Meal, UUID> {

    /**
     * Retrieves all public meals from the global database,
     * as well as the private meals belonging to the specified user.
     *
     * @param user the currently authenticated user
     * @return a list of meals available to the user (public and their own private)
     */
    @Query("SELECT m FROM Meal m WHERE m.isPublic = true OR m.user = :user")
    List<Meal> findAllAvailableForUser(@Param("user") User user);

    /**
     * Searches for meals by a partial, case-insensitive match on the Polish or English name,
     * ensuring the results are either public or belong to the specified user.
     *
     * @param name the partial name to search for
     * @param user the user requesting the search
     * @return a list of matching meals available to the user
     */
    @Query("SELECT m FROM Meal m WHERE (m.isPublic = true OR m.user = :user) AND (LOWER(m.name) LIKE LOWER(CONCAT('%', :name, '%')) OR LOWER(COALESCE(m.nameEn, '')) LIKE LOWER(CONCAT('%', :name, '%')))")
    List<Meal> searchAvailableByName(@Param("name") String name, @Param("user") User user);

    /**
     * Retrieves all meals that are marked as public (global database).
     *
     * @return a list of all public meals
     */
    List<Meal> findAllByIsPublicTrue();

    /**
     * Retrieves all private and public meals created by a specific user.
     *
     * @param user the user whose meals are being fetched
     * @return a list of meals belonging to the specified user
     */
    List<Meal> findAllByUser(User user);

    /**
     * Clears the parent link of all variants created from the given meal,
     * so that the base meal can be deleted while its variants remain as regular meals.
     *
     * @param parent the base meal that is about to be deleted
     * @return the number of detached variants
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Meal m SET m.parentMeal = NULL WHERE m.parentMeal = :parent")
    int detachVariants(@Param("parent") Meal parent);

    /**
     * Hands over the user's meals that other users have in their schedule or batch cooking,
     * so that the user's account can be deleted without removing entries from other people's plans.
     *
     * @param owner    the user whose account is about to be deleted
     * @param newOwner the user who takes over the meals
     * @return the number of transferred meals
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
        UPDATE Meal m SET m.user = :newOwner
        WHERE m.user = :owner
          AND (
              EXISTS (SELECT sm.id FROM ScheduledMeal sm WHERE sm.meal = m AND sm.user <> :owner)
              OR EXISTS (SELECT b.id FROM MealPrepBatch b WHERE b.meal = m AND b.user <> :owner)
          )
        """)
    int transferMealsUsedByOthers(@Param("owner") User owner, @Param("newOwner") User newOwner);
}