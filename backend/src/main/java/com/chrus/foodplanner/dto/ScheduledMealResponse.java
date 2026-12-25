package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealTypeEnum;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing an entry of the meal schedule returned to the client.
 * It contains the details of the meal or standalone ingredient together with its calories and macronutrients.
 * The nutritional values refer to the servings eaten by the user.
 */
@Data
@Builder
public class ScheduledMealResponse {

    /** Unique identifier of the entry. */
    private UUID id;

    /** ID of the meal. Null for a standalone ingredient. */
    private UUID mealId;

    /** ID of the standalone ingredient. Null for a meal. */
    private UUID ingredientId;

    /** ID of the meal prep batch. Null when the meal does not come from a batch. */
    private UUID batchId;

    /** Main name of the meal or ingredient. */
    private String name;

    /** English name of the meal or ingredient. Null when it was not provided. */
    private String nameEn;

    /** Unit of the servings: "portion" for meals, "g" for a standalone ingredient. */
    private String unit;

    /** Date of the entry. */
    private LocalDate scheduledDate;

    /** Optional time of the meal. */
    private LocalTime scheduledTime;

    /** Type of the meal during the day, for example breakfast or dinner. */
    private MealTypeEnum mealType;

    /** Number of servings eaten by the user, or grams of a standalone ingredient. */
    private double servings;

    /** Servings of a meal prep batch eaten by other people, not counted in the user's balance. */
    private double othersServings;

    /** True when the entry is in the diary. */
    private boolean isEaten;

    /** True for the entry that represents the cooking of the whole batch. */
    private boolean isPrepDay;

    /** True when the entry was added directly in the diary and was never planned. */
    private boolean addedInDiary;

    /** True when the ingredients were changed for this entry only. */
    private boolean ingredientsChanged;

    /** Energy of the entry in kcal. */
    private double calories;

    /** Protein in grams. */
    private double protein;

    /** Fat in grams. */
    private double fats;

    /** Carbohydrates in grams. */
    private double carbs;
}
