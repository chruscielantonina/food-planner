package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.util.UUID;

/**
 * Data Transfer Object representing the request payload for a specific ingredient within a meal.
 * It includes the unique identifier of the ingredient and its exact weight,
 * ensuring that the backend receives valid data for building the meal structure.
 */
@Data
public class MealIngredientRequest {
    @NotNull(message = "Ingredient ID is required")
    private UUID ingredientId;

    @Positive(message = "Weight must be greater than zero")
    private double weightG;
}
