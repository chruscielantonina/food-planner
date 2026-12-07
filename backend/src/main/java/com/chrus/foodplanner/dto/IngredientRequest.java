package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

@Data
public class IngredientRequest {
    private String barcode;

    @NotBlank(message = "Name is required")
    private String name;

    private String nameEn;
    private String brand;

    @PositiveOrZero(message = "Calories cannot be negative")
    private Double calories100g;

    @PositiveOrZero(message = "Protein cannot be negative")
    private Double protein100g;

    @PositiveOrZero(message = "Fats cannot be negative")
    private Double fats100g;

    @PositiveOrZero(message = "Carbs cannot be negative")
    private Double carbs100g;

    @PositiveOrZero(message = "Vitamin A cannot be negative")
    private Double vitaminA100g;

    @PositiveOrZero(message = "Vitamin C cannot be negative")
    private Double vitaminC100g;

    @PositiveOrZero(message = "Vitamin D cannot be negative")
    private Double vitaminD100g;

    @PositiveOrZero(message = "Vitamin E cannot be negative")
    private Double vitaminE100g;

    @PositiveOrZero(message = "Vitamin B12 cannot be negative")
    private Double vitaminB12100g;

    @Positive(message = "Package weight must be positive")
    private Double packageWeightG;

    @Positive(message = "Serving weight must be positive")
    private Double servingWeightG;

    @Positive(message = "Piece weight must be positive")
    private Double pieceWeightG;
}