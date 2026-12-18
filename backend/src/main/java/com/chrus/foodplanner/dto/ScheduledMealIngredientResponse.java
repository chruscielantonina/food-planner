package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.util.UUID;

/**
 * One ingredient of a scheduled meal with its nutrition per 100 g, so the client can
 * recalculate the entry while the user changes the amounts.
 */
@Data
@Builder
public class ScheduledMealIngredientResponse {
    private UUID ingredientId;
    private String name;
    private String nameEn;

    /** Amount used by this entry, in grams for one serving */
    private double gramsPerServing;

    private double calories100g;
    private double protein100g;
    private double fats100g;
    private double carbs100g;

    /** Weight of one piece in grams, so amounts can also be shown in pieces; null when unknown */
    private Double pieceWeightG;
}
