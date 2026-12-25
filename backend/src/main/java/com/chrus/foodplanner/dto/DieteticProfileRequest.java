package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.*;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * Data Transfer Object (DTO) representing the request payload for creating
 * or updating a user's dietetic profile.
 * Incorporates validation constraints to ensure that physical metrics and
 * lifestyle choices fall within acceptable business rules before processing.
 */
@Getter @Setter
public class DieteticProfileRequest {

    /** Gender of the user, used in the calorie formula and vitamin targets. */
    @NotNull(message = "Gender is required")
    private GenderEnum gender;

    /** Dietary goal: losing, maintaining or gaining weight. */
    @NotNull(message = "Dietetic goal is required")
    private DieteticGoalEnum dieteticGoal;

    /** Height in centimeters, from 100 to 250. */
    @NotNull(message = "Height is required")
    @Min(value = 100, message = "Height must be at least 100 cm")
    @Max(value = 250, message = "Height must be at most 250 cm")
    private Integer heightCm;

    /** Body weight in kilograms, from 30 to 300. */
    @NotNull(message = "Weight is required")
    @DecimalMin(value = "30.0", message = "Weight must be at least 30 kg")
    @DecimalMax(value = "300.0", message = "Weight must be at most 300 kg")
    private Double weightKg;

    /** Physical activity level of the user. */
    @NotNull(message = "Activity level is required")
    private ActivityLevelEnum activityLevel;

    /** Number of trainings per week. */
    @NotNull(message = "Training quantity is required")
    private TrainingQuantityEnum trainingQuantity;

    /** Optional list of meal types the user usually eats during the day. */
    private List<@NotNull(message = "Meal type cannot be null") MealTypeEnum> preferredMealTypes;
}