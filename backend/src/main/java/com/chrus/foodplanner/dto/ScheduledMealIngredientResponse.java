package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing one ingredient of a scheduled meal with its nutrition per 100 g.
 * Thanks to these values the client can recalculate the entry while the user changes the amounts.
 */
@Data
@Builder
public class ScheduledMealIngredientResponse {

    /** ID of the ingredient. */
    private UUID ingredientId;

    /** Main name of the ingredient, usually in Polish. */
    private String name;

    /** English name of the ingredient. Null when it was not provided. */
    private String nameEn;

    /** Amount used by this entry, in grams for one serving. */
    private double gramsPerServing;

    /** Energy value in kcal per 100 g. */
    private double calories100g;

    /** Protein content in grams per 100 g. */
    private double protein100g;

    /** Fat content in grams per 100 g. */
    private double fats100g;

    /** Carbohydrate content in grams per 100 g. */
    private double carbs100g;

    /** Weight of one piece in grams, so amounts can also be shown in pieces. Null when unknown. */
    private Double pieceWeightG;
}
