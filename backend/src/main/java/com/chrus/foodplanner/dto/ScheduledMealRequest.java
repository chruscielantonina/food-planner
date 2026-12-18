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

@Data
public class ScheduledMealRequest {
    private UUID mealId;
    private UUID ingredientId;

    @NotNull(message = "Scheduled date is required")
    private LocalDate scheduledDate;

    private LocalTime scheduledTime;

    @NotNull(message = "Meal type is required")
    private MealTypeEnum mealType;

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
