package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * Represents all generated meal slots, daily calorie/macro totals, and profile targets for a single day.
 */
@Data
@Builder
public class GeneratedDayPlanResponse {
    private LocalDate date;

    private double targetCalories;
    private double totalCalories;
    private double totalProtein;
    private double totalFats;
    private double totalCarbs;

    private double dayScore;
    private List<GeneratedMealSlotResponse> meals;
}