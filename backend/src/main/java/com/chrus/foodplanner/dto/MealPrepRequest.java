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

/**
 * Data Transfer Object (DTO) representing the request payload for creating a meal prep batch.
 * It describes the meal to be cooked and the schedule slots between which its servings are divided.
 * Servings that are not assigned to any slot stay in the batch and can be planned later.
 */
@Data
public class MealPrepRequest {

    /** ID of the meal to be cooked. */
    @NotNull(message = "Meal ID is required")
    private UUID mealId;

    /** Date on which the batch is cooked. */
    @NotNull(message = "Cooked date is required")
    private LocalDate cookedDate;

    /** Total number of cooked servings, including those for other people. */
    @Positive(message = "Total servings must be positive")
    private double totalServings;

    /**
     * Optional schedule slots to which the servings are assigned. The first one represents the cooking of the batch.
     */
    @Valid
    private List<BatchScheduleSlot> scheduleSlots;

    /**
     * A single slot in the schedule that receives servings from the batch.
     * It must contain at least one serving, either for the user or for other people.
     */
    @Data
    public static class BatchScheduleSlot {

        /** Date on which the servings will be eaten. */
        @NotNull(message = "Scheduled date is required")
        private LocalDate scheduledDate;

        /** Optional time of the meal. */
        private LocalTime scheduledTime;

        /** Type of the meal during the day, for example breakfast or dinner. */
        @NotNull(message = "Meal type is required")
        private MealTypeEnum mealType;

        /** Number of servings eaten by the user. Defaults to 1. */
        @PositiveOrZero(message = "Servings cannot be negative")
        private double servings = 1.0;

        /** Number of servings eaten by other people, not counted in the user's balance. */
        @PositiveOrZero(message = "Servings for other people cannot be negative")
        private double othersServings = 0.0;
    }
}
