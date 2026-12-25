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

    /** Unique identifier of the ingredient. */
    private UUID id;

    /** Optional product barcode. */
    private String barcode;

    /** Main name of the ingredient, usually in Polish. */
    private String name;

    /** English name of the ingredient. Null when it was not provided. */
    private String nameEn;

    /** Optional brand or manufacturer of the product. */
    private String brand;

    /** Energy value in kcal per 100 g. */
    private Double calories100g;

    /** Protein content in grams per 100 g. */
    private Double protein100g;

    /** Fat content in grams per 100 g. */
    private Double fats100g;

    /** Carbohydrate content in grams per 100 g. */
    private Double carbs100g;

    /** Vitamin A content in micrograms per 100 g. */
    private Double vitaminA100g;

    /** Vitamin C content in milligrams per 100 g. */
    private Double vitaminC100g;

    /** Vitamin D content in micrograms per 100 g. */
    private Double vitaminD100g;

    /** Vitamin E content in milligrams per 100 g. */
    private Double vitaminE100g;

    /** Vitamin B12 content in micrograms per 100 g. */
    private Double vitaminB12100g;

    /** Optional weight of the whole package in grams. */
    private Double packageWeightG;

    /** Optional weight of one serving in grams. */
    private Double servingWeightG;

    /** Optional weight of one piece in grams. */
    private Double pieceWeightG;

    /** True when the ingredient was verified by an administrator. */
    private boolean verified;

    /** ID of the user who added the ingredient. Null when it has no author. */
    private UUID userId;
}