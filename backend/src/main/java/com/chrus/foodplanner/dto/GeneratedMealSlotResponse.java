package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealTypeEnum;
import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.UUID;

/**
 * Represents a single recommended meal assigned to a specific meal slot in a generated plan preview,
 * including its scaled ingredients, nutritional breakdown, and scoring details.
 */
@Data
@Builder
public class GeneratedMealSlotResponse {
    private MealTypeEnum mealType;
    private UUID mealId;
    private String mealName;
    private String mealNameEn;
    private double servings;

    private UUID leadingIngredientId;
    private String leadingIngredientName;
    private String leadingIngredientNameEn;

    private double calories;
    private double protein;
    private double fats;
    private double carbs;

    private double totalScore;
    private double nutritionScore;
    private double pantryScore;
    private double recencyScore;

    private List<String> matchedPantryIngredients;
    private List<String> expiringSoonIngredients;
    private List<ScaledIngredientDto> ingredients;
}