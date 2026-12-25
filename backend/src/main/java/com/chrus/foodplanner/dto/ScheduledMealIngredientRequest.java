package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing one ingredient of a scheduled meal changed for that entry only.
 * The amount is given in grams for one serving, and the original recipe stays unchanged.
 */
@Data
public class ScheduledMealIngredientRequest {

    /** ID of the ingredient. */
    @NotNull(message = "Ingredient is required")
    private UUID ingredientId;

    /** Amount of the ingredient in grams for one serving. */
    @Positive(message = "Ingredient amount must be positive")
    private double gramsPerServing;
}
