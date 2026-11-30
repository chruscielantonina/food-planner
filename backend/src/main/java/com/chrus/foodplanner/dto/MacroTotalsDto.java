package com.chrus.foodplanner.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Reusable DTO representing aggregated energy (kcal) and macronutrient values (grams or percentages).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MacroTotalsDto {
    private double calories;
    private double protein;
    private double fats;
    private double carbs;
}