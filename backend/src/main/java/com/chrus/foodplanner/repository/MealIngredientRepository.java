package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.Meal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface MealIngredientRepository extends JpaRepository<Meal, UUID> {
}
