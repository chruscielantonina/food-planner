package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.Meal;
import com.chrus.foodplanner.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Repository interface for managing meals in the database.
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
}
