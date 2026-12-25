package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealTypeEnum;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Request payload for persisting a previewed (and optionally user-adjusted) meal plan
 * into the user's meal schedule.
 * It also decides what happens to meals that are already planned at the same time.
 */
@Data
public class ApplyMealPlanRequest {

    /**
     * When true, existing scheduled entries occupying the same (date, mealType) slot are replaced.
     * When false (default), already-occupied slots are preserved and skipped.
     */
    private Boolean overwriteExisting = false;

    /** Meals to be saved in the schedule. */
    @NotEmpty(message = "items cannot be empty")
    @Valid
    private List<PlannedMealItem> items;

    /** A single meal of the plan, assigned to a specific date and type of meal. */
    @Data
    public static class PlannedMealItem {

        /** Date for which the meal is planned. */
        @NotNull(message = "date is required")
        private LocalDate date;

        /** Type of the meal during the day, for example breakfast or dinner. */
        @NotNull(message = "mealType is required")
        private MealTypeEnum mealType;

        /** ID of the planned meal. */
        @NotNull(message = "mealId is required")
        private UUID mealId;

        /** Number of servings of the meal. Defaults to 1. */
        @Positive(message = "servings must be positive")
        private Double servings = 1.0;

        /** Optional time of the meal. */
        private LocalTime scheduledTime;
    }
}