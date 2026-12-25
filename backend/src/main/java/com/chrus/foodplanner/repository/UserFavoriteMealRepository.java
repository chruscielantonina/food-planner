package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.UserFavoriteMeal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Set;
import java.util.UUID;

/**
 * Repository interface for managing meals marked as favorites by users.
 * It provides methods to check, retrieve and remove the links between users and their favorite meals.
 * Basic CRUD operations are provided by {@link JpaRepository}.
 */
@Repository
public interface UserFavoriteMealRepository extends JpaRepository<UserFavoriteMeal, UUID> {

    /**
     * Retrieves the IDs of all meals marked as favorites by a user.
     *
     * @param userId the unique identifier of the user
     * @return a set of IDs of the favorite meals
     */
    @Query("SELECT ufm.meal.id FROM UserFavoriteMeal ufm WHERE ufm.user.id = :userId")
    Set<UUID> findAllMealIdsByUserId(@Param("userId") UUID userId);

    /**
     * Checks whether a user has marked a given meal as a favorite.
     *
     * @param userId the unique identifier of the user
     * @param mealId the unique identifier of the meal
     * @return true if the meal is one of the user's favorites, false otherwise
     */
    boolean existsByUserIdAndMealId(UUID userId, UUID mealId);

    /**
     * Removes a meal from the favorites of a single user.
     *
     * @param userId the unique identifier of the user
     * @param mealId the unique identifier of the meal
     */
    void deleteByUserIdAndMealId(UUID userId, UUID mealId);

    /**
     * Removes a meal from the favorites of all users. Used before the meal is deleted.
     *
     * @param mealId the unique identifier of the meal
     */
    void deleteAllByMealId(UUID mealId);
}