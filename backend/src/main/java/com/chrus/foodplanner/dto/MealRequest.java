package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;
import java.util.UUID;

/**
 * Data Transfer Object representing the request payload for creating or updating a meal.
 * It includes the meal's core details, associated ingredients with their weights, and selected tags.
 */
@Data
public class MealRequest {
    @NotBlank(message = "Meal name is required")
    private String name;

    @Min(value = 1, message = "Default servings must be at least 1")
    private Integer defaultServings;

    private UUID parentMealId;
    private UUID leadingIngredientId;

    private List<MealIngredientRequest> ingredients;
    private List<UUID> tagIds;
}