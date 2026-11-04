package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;
import java.util.UUID;

/**
 * Data Transfer Object representing the request payload for creating or updating a meal.
 * It includes the meal's core details, associated ingredients with their weights, and selected tags,
 * allowing the system to process and save the complete meal structure in a single transaction.
 */
@Data
public class MealRequest {
    @NotBlank(message = "Meal name is required")
    private String name;

    private UUID parentMealId;
    private UUID leadingIngredientId;

    private List<MealIngredientRequest> ingredients;
    private List<UUID> tagIds;
}
