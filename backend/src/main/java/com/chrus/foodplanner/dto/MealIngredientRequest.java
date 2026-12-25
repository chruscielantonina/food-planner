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

    /** ID of the ingredient used in the meal. */
    @NotNull(message = "Ingredient ID is required")
    private UUID ingredientId;

    /** Weight of the ingredient in grams for the whole recipe. */
    @Positive(message = "Weight must be greater than zero")
    private double weightG;
}
