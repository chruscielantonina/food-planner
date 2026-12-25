package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealTypeEnum;
import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.UUID;

/**
 * Represents a single recommended meal assigned to a specific meal slot in a generated plan preview,
 * including its scaled ingredients, nutritional breakdown, and scoring details.
 * It is also used for the results of single-meal recommendations.
 */
@Data
@Builder
public class GeneratedMealSlotResponse {

    /** Type of meal for which the meal is recommended. */
    private MealTypeEnum mealType;

    /** ID of the recommended meal. */
    private UUID mealId;

    /** Main name of the meal. */
    private String mealName;

    /** English name of the meal. Null when it was not provided. */
    private String mealNameEn;

    /** Recommended number of servings. */
    private double servings;

    /** ID of the leading ingredient of the meal. */
    private UUID leadingIngredientId;

    /** Main name of the leading ingredient. */
    private String leadingIngredientName;

    /** English name of the leading ingredient. */
    private String leadingIngredientNameEn;

    /** Energy of the recommended servings in kcal. */
    private double calories;

    /** Protein in the recommended servings in grams. */
    private double protein;

    /** Fat in the recommended servings in grams. */
    private double fats;

    /** Carbohydrates in the recommended servings in grams. */
    private double carbs;

    /** Sum of the nutrition, pantry and recency scores (at most 100 points). */
    private double totalScore;

    /** Points for matching the calorie and macronutrient targets of the slot (at most 50). */
    private double nutritionScore;

    /** Points for using products from the pantry, especially those expiring soon (at most 30). */
    private double pantryScore;

    /** Points for not having planned the meal recently (at most 20). */
    private double recencyScore;

    /** Names of the ingredients for which the pantry stock covers the whole needed amount. */
    private List<String> matchedPantryIngredients;

    /** Names of the matched ingredients that expire within the next 3 days. */
    private List<String> expiringSoonIngredients;

    /** Ingredients of the meal scaled to the recommended number of servings. */
    private List<ScaledIngredientDto> ingredients;
}