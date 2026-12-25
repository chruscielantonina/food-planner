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
 * Optional settings control the choice of meals and the number of servings.
 */
@Data
public class SingleMealRecommendationRequest {

    /** Day for which a meal is recommended. */
    @NotNull(message = "date is required")
    private LocalDate date;

    /** Type of meal to be filled or replaced. */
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

    /** When true (default), meals that use non-expired pantry products receive bonus points. */
    private Boolean prioritizePantry = true;

    /** Maximum number of returned recommendations, from 1 to 20. Defaults to 5. */
    @Min(value = 1, message = "limit must be at least 1")
    @Max(value = 20, message = "limit cannot exceed 20")
    private Integer limit = 5;

    /** Group of meals from which the recommendations are chosen. Defaults to all available meals. */
    private MealSourceEnum mealSource = MealSourceEnum.ALL;
}