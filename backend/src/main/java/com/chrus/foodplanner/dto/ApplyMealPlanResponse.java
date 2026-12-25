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
 * It contains the numbers of saved, replaced and skipped meals and the list of entries that were created.
 */
@Data
@Builder
public class ApplyMealPlanResponse {

    /** Number of new entries saved in the schedule. */
    private int savedCount;

    /** Number of existing entries replaced by the new plan. */
    private int replacedCount;

    /** Number of plan items skipped because their slot was already occupied. */
    private int skippedCount;

    /** Details of the saved entries. */
    private List<AppliedMealEntry> savedEntries;

    /** A single schedule entry created from the plan. */
    @Data
    @Builder
    public static class AppliedMealEntry {

        /** ID of the created schedule entry. */
        private UUID scheduledMealId;

        /** Date for which the meal is planned. */
        private LocalDate date;

        /** Optional time of the meal. */
        private LocalTime scheduledTime;

        /** Type of the meal during the day, for example breakfast or dinner. */
        private MealTypeEnum mealType;

        /** ID of the planned meal. */
        private UUID mealId;

        /** Main name of the meal. */
        private String mealName;

        /** English name of the meal. Null when it was not provided. */
        private String mealNameEn;

        /** Number of planned servings. */
        private double servings;
    }
}