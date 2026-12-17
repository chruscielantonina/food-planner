package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class MealPrepBatchResponse {
    private UUID id;
    private UUID mealId;
    private String mealName;
    private String mealNameEn;

    private LocalDate cookedDate;
    private double totalServings;
    private double remainingServings;
    private double othersServings;

    private double caloriesPerServing;
    private double proteinPerServing;
    private double fatsPerServing;
    private double carbsPerServing;

    private List<ScheduledMealResponse> scheduledMeals;
}
