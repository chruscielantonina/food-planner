package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealTypeEnum;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

@Data
public class MealPrepRequest {
    @NotNull(message = "Meal ID is required")
    private UUID mealId;

    @NotNull(message = "Cooked date is required")
    private LocalDate cookedDate;

    @Positive(message = "Total servings must be positive")
    private double totalServings;

    @Valid
    private List<BatchScheduleSlot> scheduleSlots;

    @Data
    public static class BatchScheduleSlot {
        @NotNull(message = "Scheduled date is required")
        private LocalDate scheduledDate;

        private LocalTime scheduledTime;

        @NotNull(message = "Meal type is required")
        private MealTypeEnum mealType;

        @PositiveOrZero(message = "Servings cannot be negative")
        private double servings = 1.0;

        @PositiveOrZero(message = "Servings for other people cannot be negative")
        private double othersServings = 0.0;
    }
}
