package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealTypeEnum;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

@Data
public class ScheduledMealUpdateRequest {
    private UUID mealId;
    private UUID ingredientId;

    @Positive(message = "Servings / quantity must be positive")
    private Double servings;

    private Boolean isEaten;
    private MealTypeEnum mealType;
    private LocalDate scheduledDate;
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

    /**
     * When true, the entry goes back to its meal's recipe.
     */
    private Boolean resetIngredients;
}
