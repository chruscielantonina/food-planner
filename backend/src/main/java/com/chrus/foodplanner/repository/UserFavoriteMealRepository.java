package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.UserFavoriteMeal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Set;
import java.util.UUID;

@Repository
public interface UserFavoriteMealRepository extends JpaRepository<UserFavoriteMeal, UUID> {

    @Query("SELECT ufm.meal.id FROM UserFavoriteMeal ufm WHERE ufm.user.id = :userId")
    Set<UUID> findAllMealIdsByUserId(@Param("userId") UUID userId);

    boolean existsByUserIdAndMealId(UUID userId, UUID mealId);

    void deleteByUserIdAndMealId(UUID userId, UUID mealId);

    void deleteAllByMealId(UUID mealId);
}