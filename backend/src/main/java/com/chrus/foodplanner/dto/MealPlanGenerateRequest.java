package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealSourceEnum;
import com.chrus.foodplanner.model.enums.MealTypeEnum;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Request payload for generating an automatic meal plan preview for a single day or date range.
 * Besides the dates, it contains optional settings that control the choice of meals and the number of servings.
 */
@Data
public class MealPlanGenerateRequest {

    /** First day of the plan. */
    @NotNull(message = "dateFrom is required")
    private LocalDate dateFrom;

    /** Last day of the plan. */
    @NotNull(message = "dateTo is required")
    private LocalDate dateTo;

    /**
     * Optional list of meal slots to fill each day.
     * Falls back to preferredMealTypes from DieteticProfile, or BREAKFAST/LUNCH/DINNER if unset.
     */
    private List<MealTypeEnum> mealTypes;

    /**
     * When true (default), each meal's servings are automatically scaled within [0.5, 2.5] (0.1 step)
     * to fit the slot's calorie target, rounded according to the user's DieteticGoalEnum.
     * When false, fixed {@code servingsPerMeal} is used for every slot.
     */
    private Boolean autoScaleServings = true;

    /**
     * Fixed number of servings per meal slot used when {@code autoScaleServings} is false
     * (or as fallback when a meal has 0 kcal). Defaults to 1.0.
     */
    @Positive(message = "servingsPerMeal must be positive")
    private Double servingsPerMeal = 1.0;

    /**
     * When true (default), meals using non-expired pantry items, especially those expiring soon,
     * receive bonus Zero Waste points during candidate scoring.
     */
    private Boolean prioritizePantry = true;

    /**
     * Allowed daily calorie deviation percentage around targetCalories (defaults to 5%, at most 20%).
     * When the goal is to lose or gain weight, the deviation against that goal is limited to 3%.
     */
    @Min(value = 1, message = "calorieTolerancePercent must be at least 1")
    @Max(value = 20, message = "calorieTolerancePercent cannot exceed 20")
    private Integer calorieTolerancePercent = 5;

    /**
     * When true, the plan is meant to replace the entries already scheduled in the generated slots.
     * When false (default), only empty slots are filled, and the meals already scheduled on a day
     * count towards its targets.
     */
    private Boolean overwriteExisting = false;

    /** Group of meals from which the plan is generated. Defaults to all available meals. */
    private MealSourceEnum mealSource = MealSourceEnum.ALL;

    /**
     * Optional meals to skip in this run, used when regenerating a single preview day so the result
     * differs from what the user has already seen. A slot ignores this list when it would leave
     * the slot with no candidates.
     */
    private List<UUID> excludeMealIds;

    /**
     * Optional meals already placed on other days of the current (not yet saved) preview.
     * They are treated like scheduled meals in the recency score, so a regenerated day
     * avoids repeating meals from neighbouring preview days, and their ingredients
     * are treated as already used in the pantry.
     */
    @Valid
    private List<PlannedMealContext> contextMeals;

    /**
     * A meal placed on a given date in the unsaved preview.
     */
    @Data
    public static class PlannedMealContext {

        /** Date on which the meal is placed in the preview. */
        @NotNull(message = "date is required")
        private LocalDate date;

        /** ID of the meal placed in the preview. */
        @NotNull(message = "mealId is required")
        private UUID mealId;

        /** Meal of the day in which the meal is placed in the preview. */
        private MealTypeEnum mealType;

        /** Number of servings in the preview. Without it, the meal does not reserve pantry products. */
        @Positive(message = "servings must be positive")
        private Double servings;
    }
}