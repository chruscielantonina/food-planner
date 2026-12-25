package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealTypeEnum;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.Valid;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing the request payload for adding an entry to the meal schedule.
 * The entry contains either a meal or a standalone ingredient, but not both.
 * It can be planned in the calendar or added directly in the diary.
 */
@Data
public class ScheduledMealRequest {

    /** ID of the scheduled meal. Null for a standalone ingredient. */
    private UUID mealId;

    /** ID of the scheduled ingredient. Null for a meal. */
    private UUID ingredientId;

    /** Date of the entry. */
    @NotNull(message = "Scheduled date is required")
    private LocalDate scheduledDate;

    /** Optional time of the meal. */
    private LocalTime scheduledTime;

    /** Type of the meal during the day, for example breakfast or dinner. */
    @NotNull(message = "Meal type is required")
    private MealTypeEnum mealType;

    /** Number of servings of a meal, or grams of a standalone ingredient. Defaults to 1. */
    @Positive(message = "Servings / quantity must be positive")
    private double servings = 1.0;

    /** True when the entry is added directly in the diary (it is stored as already moved to the diary). */
    private boolean addedInDiary;

    /**
     * Ingredients of the meal changed for this entry only, in grams for one serving.
     * Null (or a list equal to the recipe) keeps the meal's recipe.
     */
    @Valid
    private List<ScheduledMealIngredientRequest> ingredients;
}
