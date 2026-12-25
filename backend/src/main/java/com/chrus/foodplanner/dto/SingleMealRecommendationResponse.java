package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealTypeEnum;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * Response DTO containing ranked single-meal recommendations tailored to remaining
 * daily calories, leading-ingredient uniqueness, and pantry stock.
 * It also shows the calorie values on which the recommendations are based.
 */
@Data
@Builder
public class SingleMealRecommendationResponse {

    /** Day for which the meals are recommended. */
    private LocalDate date;

    /** Type of meal for which the meals are recommended. */
    private MealTypeEnum mealType;

    /** Daily calorie target in kcal. */
    private double dailyTargetCalories;

    /** Energy of the entries already scheduled for the day in kcal, without the meal being replaced. */
    private double alreadyScheduledCalories;

    /** Calories left for the day in kcal. Negative when the target is already exceeded. */
    private double remainingDailyCalories;

    /** Calorie target of the recommended meal in kcal. */
    private double slotTargetCalories;

    /** Recommended meals, best match first. */
    private List<GeneratedMealSlotResponse> recommendations;

    /** Messages about compromises made during the selection, for example a repeated leading ingredient. */
    private List<String> warnings;
}