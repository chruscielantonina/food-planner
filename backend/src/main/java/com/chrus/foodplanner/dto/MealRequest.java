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
 * It includes the meal's core details, associated ingredients with their weights, and selected tags.
 */
@Data
public class MealRequest {
    private String name;

    @Size(max = 255, message = "English name is too long")
    private String nameEn;

    @Min(value = 1, message = "Default servings must be at least 1")
    private Integer defaultServings;

    private UUID parentMealId;
    private UUID leadingIngredientId;

    private List<MealIngredientRequest> ingredients;
    private List<UUID> tagIds;

    /**
     * Recipe steps in the order they should be performed. Blank steps are ignored.
     */
    @Size(max = 50, message = "A recipe can have at most 50 steps")
    private List<@Size(max = 2000, message = "A recipe step is too long") String> recipeSteps;

    /**
     * At least one of the names is required: a user of the English interface may give only the English name.
     */
    @JsonIgnore
    @AssertTrue(message = "Meal name is required (Polish or English)")
    public boolean isAnyNameProvided() {
        return hasText(name) || hasText(nameEn);
    }

    /**
     * Returns the trimmed main (Polish) name, falling back to the English name when the Polish one is missing.
     */
    public String resolveName() {
        return hasText(name) ? name.trim() : nameEn.trim();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}