package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * Represents all generated meal slots, daily calorie/macro totals, and the calorie target for a single day.
 * It is a part of the plan preview, so the meals are not saved in the schedule yet.
 */
@Data
@Builder
public class GeneratedDayPlanResponse {

    /** Day for which the meals were generated. */
    private LocalDate date;

    /** Daily calorie target in kcal. */
    private double targetCalories;

    /** Total energy of the generated meals in kcal. */
    private double totalCalories;

    /** Total protein of the generated meals in grams. */
    private double totalProtein;

    /** Total fat of the generated meals in grams. */
    private double totalFats;

    /** Total carbohydrates of the generated meals in grams. */
    private double totalCarbs;

    /** Overall score of the selected combination of meals. A higher value means a better match. */
    private double dayScore;

    /** Meals generated for the individual slots of the day. */
    private List<GeneratedMealSlotResponse> meals;
}