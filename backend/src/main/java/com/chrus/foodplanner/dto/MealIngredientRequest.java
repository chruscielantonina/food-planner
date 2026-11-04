package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.util.UUID;

@Data
public class MealIngredientRequest {
    @NotNull(message = "Ingredient ID is required")
    private UUID ingredientId;

    @Positive(message = "Weight must be greater than zero")
    private double weightG;
}
