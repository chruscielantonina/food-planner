package com.chrus.foodplanner.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing a meal returned to the client.
 * It contains the full recipe with ingredients, tags and preparation steps,
 * as well as information whether the meal is public and marked as a favorite by the current user.
 */
@Data
@Builder
public class MealResponse {

    /** Unique identifier of the meal. */
    private UUID id;

    /** ID of the owner of the meal. */
    private UUID userId;

    /** Main name of the meal, usually in Polish. */
    private String name;

    /** English name of the meal. Null when it was not provided. */
    private String nameEn;

    /** Number of servings obtained from the given ingredient amounts. */
    private int defaultServings;

    /** True when the meal is shared to the global database. */
    @JsonProperty("isPublic")
    private boolean isPublic;

    /** True when the current user marked the meal as a favorite. */
    @JsonProperty("isFavorite")
    private boolean isFavorite;

    /** ID of the base meal. Null when the meal is not a variant. */
    private UUID parentMealId;

    /** ID of the leading ingredient. Null when it was not selected. */
    private UUID leadingIngredientId;

    /** Main name of the leading ingredient. */
    private String leadingIngredientName;

    /** English name of the leading ingredient. */
    private String leadingIngredientNameEn;

    /** Date and time when the meal was created. */
    private LocalDateTime createdAt;

    /** Ingredients of the meal with their weights. */
    private List<MealIngredientResponse> ingredients;

    /** Tags assigned to the meal. */
    private List<TagResponse> tags;

    /** Preparation steps in the order they should be performed. */
    private List<String> recipeSteps;
}