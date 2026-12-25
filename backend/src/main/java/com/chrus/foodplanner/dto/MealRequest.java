package com.chrus.foodplanner.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;
import java.util.UUID;

/**
 * Data Transfer Object representing the request payload for creating or updating a meal.
 * It includes the meal's core details, associated ingredients with their weights, selected tags and recipe steps.
 * At least one of the names, Polish or English, is required.
 */
@Data
public class MealRequest {

    /** Main (Polish) name. Optional when the English name is given. */
    private String name;

    /** English name. Optional when the Polish name is given. */
    @Size(max = 255, message = "English name is too long")
    private String nameEn;

    /** Number of servings obtained from the given ingredient amounts. A new meal without this value gets 1. */
    @Min(value = 1, message = "Default servings must be at least 1")
    private Integer defaultServings;

    /** ID of the base meal. Null when the meal is not a variant. */
    private UUID parentMealId;

    /** Optional ID of the main ingredient of the meal. */
    private UUID leadingIngredientId;

    /** Ingredients of the meal with their weights. */
    private List<MealIngredientRequest> ingredients;

    /** IDs of the tags assigned to the meal. */
    private List<UUID> tagIds;

    /**
     * Recipe steps in the order they should be performed. Blank steps are ignored.
     */
    @Size(max = 50, message = "A recipe can have at most 50 steps")
    private List<@Size(max = 2000, message = "A recipe step is too long") String> recipeSteps;

    /**
     * Checks whether at least one of the names was provided. A user of the English interface may give only
     * the English name.
     *
     * @return true if the Polish or English name is not blank
     */
    @JsonIgnore
    @AssertTrue(message = "Meal name is required (Polish or English)")
    public boolean isAnyNameProvided() {
        return hasText(name) || hasText(nameEn);
    }

    /**
     * Returns the trimmed main (Polish) name, falling back to the English name when the Polish one is missing.
     *
     * @return the name to be saved as the main one
     */
    public String resolveName() {
        return hasText(name) ? name.trim() : nameEn.trim();
    }

    /**
     * Checks whether the text contains anything other than whitespace.
     *
     * @param value the text to check
     * @return true if the text is neither null nor blank
     */
    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}