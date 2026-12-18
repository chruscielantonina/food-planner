package com.chrus.foodplanner.dto;

import jakarta.validation.Valid;
import lombok.Data;

import java.util.List;
import java.util.UUID;

/**
 * Asks which pantry products would be used up by meals.
 * Either lists saved schedule entries (meals about to be moved to the diary), or describes
 * one entry that is about to be added in the diary (mealId or ingredientId with servings).
 */
@Data
public class PantryConsumptionPreviewRequest {

    private List<UUID> scheduledMealIds;

    private UUID mealId;
    private UUID ingredientId;
    /** Portions of a meal, or grams of a single ingredient */
    private Double servings;

    /**
     * Ingredients of the meal changed for this entry, in grams for one serving.
     * Null means the meal's recipe.
     */
    @Valid
    private List<ScheduledMealIngredientRequest> ingredients;
}
