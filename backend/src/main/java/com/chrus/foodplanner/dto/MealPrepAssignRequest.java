package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealTypeEnum;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Data Transfer Object (DTO) representing the request payload for assigning servings from a cooked batch to the
 * schedule. The number of servings cannot exceed the number of servings remaining in the batch.
 */
@Data
public class MealPrepAssignRequest {

    /** Date on which the servings will be eaten. */
    @NotNull(message = "Scheduled date is required")
    private LocalDate scheduledDate;

    /** Optional time of the meal. */
    private LocalTime scheduledTime;

    /** Type of the meal during the day, for example breakfast or dinner. */
    @NotNull(message = "Meal type is required")
    private MealTypeEnum mealType;

    /** Number of servings taken from the batch. Defaults to 1. */
    @Positive(message = "Servings must be positive")
    private double servings = 1.0;
}