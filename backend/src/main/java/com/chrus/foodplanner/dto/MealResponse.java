package com.chrus.foodplanner.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class MealResponse {
    private UUID id;
    private UUID userId;
    private String name;
    private String nameEn;
    private int defaultServings;
    @JsonProperty("isPublic")
    private boolean isPublic;
    @JsonProperty("isFavorite")
    private boolean isFavorite;
    private UUID parentMealId;

    private UUID leadingIngredientId;
    private String leadingIngredientName;
    private String leadingIngredientNameEn;

    private LocalDateTime createdAt;

    private List<MealIngredientResponse> ingredients;
    private List<TagResponse> tags;
    private List<String> recipeSteps;
}