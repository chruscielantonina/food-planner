package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class MealResponse {
    private UUID id;
    private String name;
    private UUID parentMealId;
    private UUID leadingIngredientId;
    private LocalDateTime createdAt;

    private List<MealIngredientResponse> ingredients;
    private List<UUID> tagIds;
}
