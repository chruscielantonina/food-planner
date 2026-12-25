package com.chrus.foodplanner.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * Data Transfer Object representing a specific ingredient within a meal.
 * It includes the exact weight used and the full details of the ingredient,
 * allowing the client side to display and calculate nutritional values without additional requests.
 */
@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class MealIngredientResponse {

    /** Unique identifier of the meal ingredient entry. */
    private UUID id;

    /** Full details of the ingredient. */
    private IngredientResponse ingredient;

    /** Weight of the ingredient in grams for the whole recipe. */
    private double weightG;
}
