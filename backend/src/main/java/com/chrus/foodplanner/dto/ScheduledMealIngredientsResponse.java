package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing the ingredients of a scheduled meal.
 * It contains both the list the entry uses and the meal's recipe,
 * so the client can show what was changed and bring the recipe back.
 */
@Data
@Builder
public class ScheduledMealIngredientsResponse {

    /** ID of the schedule entry. */
    private UUID scheduledMealId;

    /** Number of servings eaten by the user. */
    private double servings;

    /** True when the ingredients were changed for this entry. */
    private boolean ingredientsChanged;

    /** False for meal prep entries: the pot is cooked from the recipe, so it cannot be changed per entry. */
    private boolean editable;

    /** Ingredients used by this entry. */
    private List<ScheduledMealIngredientResponse> ingredients;

    /** Ingredients of the original recipe. */
    private List<ScheduledMealIngredientResponse> recipe;

    /** Preparation steps of the meal, in order. */
    private List<String> recipeSteps;
}
