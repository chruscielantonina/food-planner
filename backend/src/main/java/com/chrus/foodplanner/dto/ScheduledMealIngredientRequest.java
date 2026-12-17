package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.util.UUID;

/**
 * One ingredient of a scheduled meal changed for that entry only, in grams for one serving.
 */
@Data
public class ScheduledMealIngredientRequest {

    @NotNull(message = "Ingredient is required")
    private UUID ingredientId;

    @Positive(message = "Ingredient amount must be positive")
    private double gramsPerServing;
}
