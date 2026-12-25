package com.chrus.foodplanner.dto;

import jakarta.validation.Valid;
import lombok.Data;

import java.util.List;
import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing a question about which pantry products would be used up by meals.
 * It either lists saved schedule entries (meals about to be moved to the diary), or describes
 * one entry that is about to be added in the diary (mealId or ingredientId with servings).
 */
@Data
public class PantryConsumptionPreviewRequest {

    /** IDs of saved schedule entries. When given, the remaining fields are ignored. */
    private List<UUID> scheduledMealIds;

    /** ID of the meal about to be added in the diary. */
    private UUID mealId;

    /** ID of the standalone ingredient about to be added in the diary. */
    private UUID ingredientId;

    /** Portions of a meal, or grams of a single ingredient. */
    private Double servings;

    /**
     * Ingredients of the meal changed for this entry, in grams for one serving.
     * Null means the meal's recipe.
     */
    @Valid
    private List<ScheduledMealIngredientRequest> ingredients;
}
