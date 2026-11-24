package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Data Transfer Object representing the complete response payload for a meal.
 * It includes the core details, nested lists of full ingredient data, and associated tags,
 * allowing the client side to display the entire meal view and nutritional summary without additional requests.
 */
@Data
@Builder
public class MealResponse {
    private UUID id;
    private String name;
    private int defaultServings;
    private UUID parentMealId;

    private UUID leadingIngredientId;
    private String leadingIngredientName;

    private LocalDateTime createdAt;

    private List<MealIngredientResponse> ingredients;
    private List<TagResponse> tags;
}
