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
    private UUID id;
    private GenderEnum gender;
    private DieteticGoalEnum dieteticGoal;
    private int heightCm;
    private double weightKg;
    private ActivityLevelEnum activityLevel;
    private TrainingQuantityEnum trainingQuantity;
    private List<MealTypeEnum> preferredMealTypes;
    private int targetCalories;
    private double targetProteinG;
    private double targetFatsG;
    private double targetCarbsG;
    private double targetVitaminAMcg;
    private double targetVitaminCMg;
    private double targetVitaminDMcg;
    private double targetVitaminEMg;
    private double targetVitaminB12Mcg;
    private LocalDateTime updatedAt;
    private int calculatedCalories;
    private Integer customCalories;
    private MacroTargetModeEnum macroMode;
    private Integer proteinPercent;
    private Integer fatsPercent;
    private Integer carbsPercent;
}
