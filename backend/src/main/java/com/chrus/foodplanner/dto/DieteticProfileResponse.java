package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.*;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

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
}