package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.UUID;

/**
 * Ingredients of a scheduled meal: the list the entry uses and the meal's recipe,
 * so the client can show what was changed and bring the recipe back.
 */
@Data
@Builder
public class ScheduledMealIngredientsResponse {
    private UUID scheduledMealId;
    private double servings;

    /** True when the ingredients were changed for this entry */
    private boolean ingredientsChanged;

    /** False for meal prep entries: the pot is cooked from the recipe, so it cannot be changed per entry */
    private boolean editable;

    private List<ScheduledMealIngredientResponse> ingredients;
    private List<ScheduledMealIngredientResponse> recipe;

    /** Preparation steps of the meal, in order */
    private List<String> recipeSteps;
}
