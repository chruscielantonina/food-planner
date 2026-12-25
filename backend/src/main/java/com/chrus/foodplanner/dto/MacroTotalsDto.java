package com.chrus.foodplanner.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Reusable DTO representing aggregated energy (kcal) and macronutrient values (grams or percentages).
 * The meaning of the values depends on the field in which the object is used.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MacroTotalsDto {

    /** Energy in kcal, or its percentage of the target. */
    private double calories;

    /** Protein in grams, or its percentage of the target. */
    private double protein;

    /** Fat in grams, or its percentage of the target. */
    private double fats;

    /** Carbohydrates in grams, or their percentage of the target. */
    private double carbs;
}