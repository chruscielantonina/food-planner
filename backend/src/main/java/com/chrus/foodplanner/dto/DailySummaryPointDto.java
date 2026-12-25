package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;

/**
 * Represents a single day's aggregated planned and eaten macronutrient totals
 * within a multi-day period summary (suitable for time-series charts).
 * Days without any meals are also included, with all values equal to zero.
 */
@Data
@Builder
public class DailySummaryPointDto {

    /** Day to which the totals refer. */
    private LocalDate date;

    /** Number of entries planned for the day. */
    private int plannedMealsCount;

    /** Number of entries eaten on the day. */
    private int eatenMealsCount;

    /** Total calories and macronutrients of the planned entries. */
    private MacroTotalsDto planned;

    /** Total calories and macronutrients of the eaten entries. */
    private MacroTotalsDto eaten;
}