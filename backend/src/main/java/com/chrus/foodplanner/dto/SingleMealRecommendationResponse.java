package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealTypeEnum;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * Response DTO containing ranked single-meal recommendations tailored to remaining
 * daily calories, leading-ingredient uniqueness, and pantry stock.
 */
@Data
@Builder
public class SingleMealRecommendationResponse {
    private LocalDate date;
    private MealTypeEnum mealType;

    private double dailyTargetCalories;
    private double alreadyScheduledCalories;
    private double remainingDailyCalories;
    private double slotTargetCalories;

    private List<GeneratedMealSlotResponse> recommendations;
    private List<String> warnings;
}