package com.chrus.foodplanner.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing the response payload for a food ingredient.
 * Contains nutritional values per 100 grams, optional weight conversions, and metadata
 * such as the unique ID, verification status for community quality control and the ID of the user who added it.
 */
@Getter
@Builder
@AllArgsConstructor
public class IngredientResponse {
    private UUID id;
    private String barcode;
    private String name;
    private String nameEn;
    private String brand;
    private Double calories100g;
    private Double protein100g;
    private Double fats100g;
    private Double carbs100g;
    private Double vitaminA100g;
    private Double vitaminC100g;
    private Double vitaminD100g;
    private Double vitaminE100g;
    private Double vitaminB12100g;
    private Double packageWeightG;
    private Double servingWeightG;
    private Double pieceWeightG;
    private boolean verified;
    private UUID userId;
}