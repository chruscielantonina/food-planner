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
    private UUID id;
    private IngredientResponse ingredient;
    private double weightG;
}
