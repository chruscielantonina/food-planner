package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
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

    @Size(max = 100, message = "English name must be at most 100 characters")
    private String nameEn;

    @Size(max = 100, message = "Brand must be at most 100 characters")
    private String brand;

    @PositiveOrZero(message = "Calories must be zero or positive")
    private Double calories100g;

    @PositiveOrZero(message = "Protein must be zero or positive")
    private Double protein100g;

    @PositiveOrZero(message = "Fats must be zero or positive")
    private Double fats100g;

    @PositiveOrZero(message = "Carbs must be zero or positive")
    private Double carbs100g;

    @PositiveOrZero
    private Double vitaminA100g;

    @PositiveOrZero
    private Double vitaminC100g;

    @PositiveOrZero
    private Double vitaminD100g;

    @PositiveOrZero
    private Double vitaminE100g;

    @PositiveOrZero
    private Double vitaminB12100g;
}