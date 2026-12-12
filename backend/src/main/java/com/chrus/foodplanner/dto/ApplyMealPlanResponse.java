package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealTypeEnum;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Response DTO summarizing the result of applying a generated meal plan to the user's schedule.
 */
@Data
@Builder
public class ApplyMealPlanResponse {
    private int savedCount;
    private int replacedCount;
    private int skippedCount;
    private List<AppliedMealEntry> savedEntries;

    @Data
    @Builder
    public static class AppliedMealEntry {
        private UUID scheduledMealId;
        private LocalDate date;
        private LocalTime scheduledTime;
        private MealTypeEnum mealType;
        private UUID mealId;
        private String mealName;
        private String mealNameEn;
        private double servings;
    }
}