package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealTypeEnum;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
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
}