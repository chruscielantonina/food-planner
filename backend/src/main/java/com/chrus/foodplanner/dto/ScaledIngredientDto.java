package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.util.UUID;

/**
 * Represents a single recipe ingredient scaled to the recommended number of servings.
 * It is used in generated plans and single-meal recommendations.
 */
@Data
@Builder
public class ScaledIngredientDto {

    /** ID of the ingredient. */
    private UUID ingredientId;

    /** Main name of the ingredient. */
    private String ingredientName;

    /** English name of the ingredient. Null when it was not provided. */
    private String ingredientNameEn;

    /** Weight of the ingredient in grams for the recommended servings. */
    private double weightG;
}