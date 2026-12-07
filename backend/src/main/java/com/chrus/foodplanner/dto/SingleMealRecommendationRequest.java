package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealSourceEnum;
import com.chrus.foodplanner.model.enums.MealTypeEnum;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Request payload for recommending top candidate meals for a single schedule slot
 * (either filling an empty slot or replacing an existing scheduled meal).
 */
@Data
public class SingleMealRecommendationRequest {

    @NotNull(message = "date is required")
    private LocalDate date;

    @NotNull(message = "mealType is required")
    private MealTypeEnum mealType;

    /**
     * Optional ID of an existing ScheduledMeal being replaced. Its calories, meal ID,
     * and leading ingredient are excluded from the day's already-scheduled context.
     */
    private UUID replaceScheduledMealId;

    /**
     * Optional list of meal IDs to skip (e.g. proposals the user already dismissed).
     */
    private List<UUID> excludeMealIds;

    /**
     * When true (default), candidate servings are automatically scaled within [0.5, 2.5] (0.1 step)
     * to fit the slot's remaining calorie target, rounded according to the user's DieteticGoalEnum.
     */
    private Boolean autoScaleServings = true;

    /**
     * Fixed servings count used when {@code autoScaleServings} is false (defaults to 1.0).
     */
    @Positive(message = "servings must be positive")
    private Double servings = 1.0;

    /**
     * Optional manual calorie target for this slot. When omitted, the target is computed
     * automatically from remaining daily calories and remaining unfilled slots.
     */
    @Positive(message = "targetCaloriesOverride must be positive")
    private Double targetCaloriesOverride;

    private Boolean prioritizePantry = true;

    @Min(value = 1, message = "limit must be at least 1")
    @Max(value = 20, message = "limit cannot exceed 20")
    private Integer limit = 5;

    private MealSourceEnum mealSource = MealSourceEnum.ALL;
}