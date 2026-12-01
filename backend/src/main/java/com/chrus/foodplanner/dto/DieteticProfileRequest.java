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

    @NotNull(message = "Gender is required")
    private GenderEnum gender;

    @NotNull(message = "Dietetic goal is required")
    private DieteticGoalEnum dieteticGoal;

    @NotNull(message = "Height is required")
    @Min(value = 100, message = "Height must be at least 100 cm")
    @Max(value = 250, message = "Height must be at most 250 cm")
    private Integer heightCm;

    @NotNull(message = "Weight is required")
    @DecimalMin(value = "30.0", message = "Weight must be at least 30 kg")
    @DecimalMax(value = "300.0", message = "Weight must be at most 300 kg")
    private Double weightKg;

    @NotNull(message = "Activity level is required")
    private ActivityLevelEnum activityLevel;

    @NotNull(message = "Training quantity is required")
    private TrainingQuantityEnum trainingQuantity;

    private List<@NotNull(message = "Meal type cannot be null") MealTypeEnum> preferredMealTypes;
}