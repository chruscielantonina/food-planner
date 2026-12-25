package com.chrus.foodplanner.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * Data Transfer Object (DTO) representing the request payload for creating or updating an ingredient.
 * Nutritional values are given per 100 grams and are optional, but they cannot be negative.
 * At least one of the names, Polish or English, is required.
 */
@Data
public class IngredientRequest {

    /** Optional product barcode. */
    private String barcode;

    /** Main (Polish) name. Optional when the English name is given. */
    private String name;

    /** English name. Optional when the Polish name is given. */
    private String nameEn;

    /** Optional brand or manufacturer of the product. */
    private String brand;

    /** Energy value in kcal per 100 g. */
    @PositiveOrZero(message = "Calories cannot be negative")
    private Double calories100g;

    /** Protein content in grams per 100 g. */
    @PositiveOrZero(message = "Protein cannot be negative")
    private Double protein100g;

    /** Fat content in grams per 100 g. */
    @PositiveOrZero(message = "Fats cannot be negative")
    private Double fats100g;

    /** Carbohydrate content in grams per 100 g. */
    @PositiveOrZero(message = "Carbs cannot be negative")
    private Double carbs100g;

    /** Vitamin A content in micrograms per 100 g. */
    @PositiveOrZero(message = "Vitamin A cannot be negative")
    private Double vitaminA100g;

    /** Vitamin C content in milligrams per 100 g. */
    @PositiveOrZero(message = "Vitamin C cannot be negative")
    private Double vitaminC100g;

    /** Vitamin D content in micrograms per 100 g. */
    @PositiveOrZero(message = "Vitamin D cannot be negative")
    private Double vitaminD100g;

    /** Vitamin E content in milligrams per 100 g. */
    @PositiveOrZero(message = "Vitamin E cannot be negative")
    private Double vitaminE100g;

    /** Vitamin B12 content in micrograms per 100 g. */
    @PositiveOrZero(message = "Vitamin B12 cannot be negative")
    private Double vitaminB12100g;

    /** Optional weight of the whole package in grams. */
    @Positive(message = "Package weight must be positive")
    private Double packageWeightG;

    /** Optional weight of one serving in grams. */
    @Positive(message = "Serving weight must be positive")
    private Double servingWeightG;

    /** Optional weight of one piece in grams. */
    @Positive(message = "Piece weight must be positive")
    private Double pieceWeightG;

    /**
     * Checks whether at least one of the names was provided. A user of the English interface may give only
     * the English name.
     *
     * @return true if the Polish or English name is not blank
     */
    @JsonIgnore
    @AssertTrue(message = "Ingredient name is required (Polish or English)")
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