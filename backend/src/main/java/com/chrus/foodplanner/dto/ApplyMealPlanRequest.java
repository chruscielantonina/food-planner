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
 */
@Data
public class ApplyMealPlanRequest {

    /**
     * When true, existing scheduled entries occupying the same (date, mealType) slot are replaced.
     * When false (default), already-occupied slots are preserved and skipped.
     */
    private Boolean overwriteExisting = false;

    @NotEmpty(message = "items cannot be empty")
    @Valid
    private List<PlannedMealItem> items;

    @Data
    public static class PlannedMealItem {

        @NotNull(message = "date is required")
        private LocalDate date;

        @NotNull(message = "mealType is required")
        private MealTypeEnum mealType;

        @NotNull(message = "mealId is required")
        private UUID mealId;

        @Positive(message = "servings must be positive")
        private Double servings = 1.0;

        private LocalTime scheduledTime;
    }
}