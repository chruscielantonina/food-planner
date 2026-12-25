package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.*;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing the response payload for a user's dietetic profile.
 * Encapsulates both the user-provided physical metrics and the effective nutritional targets
 * (macronutrients and vitamins) sent back to the client. The effective targets are either
 * calculated automatically or overridden by the user; the override settings are included
 * so the client can show which values were set manually.
 */
@Getter
@AllArgsConstructor
public class DieteticProfileResponse {

    /** Unique identifier of the profile. */
    private UUID id;

    /** Gender of the user, used in the calorie formula and vitamin targets. */
    private GenderEnum gender;

    /** Dietary goal: losing, maintaining or gaining weight. */
    private DieteticGoalEnum dieteticGoal;

    /** Height in centimeters. */
    private int heightCm;

    /** Body weight in kilograms. */
    private double weightKg;

    /** Physical activity level of the user. */
    private ActivityLevelEnum activityLevel;

    /** Number of trainings per week. */
    private TrainingQuantityEnum trainingQuantity;

    /** Types of meals the user usually eats during the day. */
    private List<MealTypeEnum> preferredMealTypes;

    /** Effective daily calorie target in kcal, either calculated or set by the user. */
    private int targetCalories;

    /** Effective daily protein target in grams. */
    private double targetProteinG;

    /** Effective daily fat target in grams. */
    private double targetFatsG;

    /** Effective daily carbohydrate target in grams. */
    private double targetCarbsG;

    /** Daily vitamin A target in micrograms. */
    private double targetVitaminAMcg;

    /** Daily vitamin C target in milligrams. */
    private double targetVitaminCMg;

    /** Daily vitamin D target in micrograms. */
    private double targetVitaminDMcg;

    /** Daily vitamin E target in milligrams. */
    private double targetVitaminEMg;

    /** Daily vitamin B12 target in micrograms. */
    private double targetVitaminB12Mcg;

    /** Date and time of the last change to the profile. */
    private LocalDateTime updatedAt;

    /** Daily calorie requirement in kcal calculated from the profile. */
    private int calculatedCalories;

    /** Daily calorie target in kcal set by the user. Null when the calculated value is used. */
    private Integer customCalories;

    /** Way of determining the macronutrient targets. */
    private MacroTargetModeEnum macroMode;

    /** Percentage of energy from protein. Null when the targets are set in grams. */
    private Integer proteinPercent;

    /** Percentage of energy from fats. Null when the targets are set in grams. */
    private Integer fatsPercent;

    /** Percentage of energy from carbohydrates. Null when the targets are set in grams. */
    private Integer carbsPercent;
}
