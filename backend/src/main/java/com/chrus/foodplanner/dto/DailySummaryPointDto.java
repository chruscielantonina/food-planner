package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;

/**
 * Represents a single day's aggregated planned and eaten macronutrient totals
 * within a multi-day period summary (suitable for time-series charts).
 */
@Data
@Builder
public class DailySummaryPointDto {
    private LocalDate date;
    private int plannedMealsCount;
    private int eatenMealsCount;
    private MacroTotalsDto planned;
    private MacroTotalsDto eaten;
}