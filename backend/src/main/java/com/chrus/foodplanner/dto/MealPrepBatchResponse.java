package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing a meal prep batch returned to the client.
 * It contains the number of cooked and remaining servings, nutritional values of one serving,
 * and the schedule entries to which the servings were assigned.
 */
@Data
@Builder
public class MealPrepBatchResponse {

    /** Unique identifier of the batch. */
    private UUID id;

    /** ID of the cooked meal. */
    private UUID mealId;

    /** Main name of the cooked meal. */
    private String mealName;

    /** English name of the meal. Null when it was not provided. */
    private String mealNameEn;

    /** Date on which the batch is cooked. */
    private LocalDate cookedDate;

    /** Total number of cooked servings, including those for other people. */
    private double totalServings;

    /** Number of servings not yet assigned to the schedule. */
    private double remainingServings;

    /** Number of assigned servings intended for other people. */
    private double othersServings;

    /** Energy of one serving in kcal. */
    private double caloriesPerServing;

    /** Protein in one serving in grams. */
    private double proteinPerServing;

    /** Fat in one serving in grams. */
    private double fatsPerServing;

    /** Carbohydrates in one serving in grams. */
    private double carbsPerServing;

    /** Schedule entries that use servings from this batch. */
    private List<ScheduledMealResponse> scheduledMeals;
}
