package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealTypeEnum;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing the request payload for a partial update of a schedule entry.
 * Fields that are null are left unchanged.
 * It is also used to replace the meal and to move the entry between the calendar and the diary.
 */
@Data
public class ScheduledMealUpdateRequest {

    /** ID of the meal that replaces the current one. Cannot be combined with ingredientId. */
    private UUID mealId;

    /** ID of the ingredient that replaces the current one. Cannot be combined with mealId. */
    private UUID ingredientId;

    /** New number of servings of a meal, or grams of a standalone ingredient. */
    @Positive(message = "Servings / quantity must be positive")
    private Double servings;

    /** True moves the entry to the diary, false moves it back to the calendar. */
    private Boolean isEaten;

    /** New type of the meal during the day. */
    private MealTypeEnum mealType;

    /** New date of the entry. */
    private LocalDate scheduledDate;

    /** New time of the meal. */
    private LocalTime scheduledTime;

    /**
     * When true, the scheduled time is removed. Needed because a null scheduledTime
     * means "leave unchanged" in this partial update.
     */
    private Boolean clearScheduledTime;

    /**
     * Ingredients of this entry only, in grams for one serving. The meal's recipe is not changed.
     * Null leaves the ingredients unchanged; a list equal to the recipe goes back to the recipe.
     */
    @Valid
    private List<ScheduledMealIngredientRequest> ingredients;

    /** When true, the entry goes back to its meal's recipe. */
    private Boolean resetIngredients;
}
