package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.Setter;

/**
 * Data Transfer Object (DTO) representing the request payload for creating or updating a food ingredient.
 * Encapsulates nutritional values per 100 grams and enforces validation rules to ensure
 * that macronutrients and vitamins cannot be negative.
 */
@Getter
@Setter
public class IngredientRequest {

    private String barcode;

    @NotBlank(message = "Name is required")
    private String name;

    @PositiveOrZero(message = "Calories must be zero or positive")
    private double calories100g;

    @PositiveOrZero(message = "Protein must be zero or positive")
    private double protein100g;

    @PositiveOrZero(message = "Fats must be zero or positive")
    private double fats100g;

    @PositiveOrZero(message = "Carbs must be zero or positive")
    private double carbs100g;

    @PositiveOrZero
    private double vitaminA100g;

    @PositiveOrZero
    private double vitaminC100g;

    @PositiveOrZero
    private double vitaminD100g;

    @PositiveOrZero
    private double vitaminE100g;

    @PositiveOrZero
    private double vitaminB12100g;
}