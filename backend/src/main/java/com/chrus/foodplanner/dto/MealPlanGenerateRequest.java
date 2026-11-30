package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealTypeEnum;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * Request payload for generating an automatic meal plan preview for a single day or date range.
 */
@Data
public class MealPlanGenerateRequest {

    @NotNull(message = "dateFrom is required")
    private LocalDate dateFrom;

    @NotNull(message = "dateTo is required")
    private LocalDate dateTo;

    /**
     * Optional list of meal slots to fill each day.
     * Falls back to preferredMealTypes from DieteticProfile, or BREAKFAST/LUNCH/DINNER if unset.
     */
    private List<MealTypeEnum> mealTypes;

    /**
     * Number of servings to plan for each generated meal slot (defaults to 1.0).
     */
    @Positive(message = "servingsPerMeal must be positive")
    private Double servingsPerMeal = 1.0;

    /**
     * When true (default), meals using non-expired pantry items — especially those expiring soon —
     * receive bonus Zero Waste points during candidate scoring.
     */
    private Boolean prioritizePantry = true;

    /**
     * Allowed daily calorie deviation percentage around targetCalories (defaults to 15%).
     */
    @Min(value = 1, message = "calorieTolerancePercent must be at least 1")
    @Max(value = 50, message = "calorieTolerancePercent cannot exceed 50")
    private Integer calorieTolerancePercent = 15;
}