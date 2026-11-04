package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
public class MealRequest {
    @NotBlank(message = "Meal name is required")
    private String name;

    private UUID parentMealId;
    private UUID leadingIngredientId;

    private List<MealIngredientRequest> ingredients;
    private List<UUID> tagIds;
}
