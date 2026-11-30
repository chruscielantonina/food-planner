package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * Response DTO providing a period nutritional summary (UC-6.3), including average daily
 * calories and macronutrients, vitamin RWS coverage, deficiency alerts, and a day-by-day breakdown.
 */
@Data
@Builder
public class PeriodSummaryResponse {
    private LocalDate dateFrom;
    private LocalDate dateTo;
    private int totalDays;
    private int daysWithPlannedMeals;
    private int daysWithEatenMeals;
    private boolean profileConfigured;

    /** Daily calorie and macro targets from DieteticProfile (or defaults). */
    private MacroTotalsDto dailyTargets;

    /** Cumulative planned calories and macros across the whole period. */
    private MacroTotalsDto plannedTotals;

    /** Cumulative eaten calories and macros across the whole period. */
    private MacroTotalsDto eatenTotals;

    /** Average daily planned calories and macros (plannedTotals / totalDays). */
    private MacroTotalsDto plannedDailyAverage;

    /** Average daily eaten calories and macros (eatenTotals / totalDays). */
    private MacroTotalsDto eatenDailyAverage;

    /** Average daily target realization percentage based on planned meals. */
    private MacroTotalsDto plannedTargetPercent;

    /** Average daily target realization percentage based on eaten meals. */
    private MacroTotalsDto eatenTargetPercent;

    /** Vitamin intake, RWS coverage, and deficiency status across the period. */
    private List<VitaminStatusDto> vitamins;

    /** Vitamin names below the RWS deficiency threshold for planned meals. */
    private List<String> plannedDeficiencies;

    /** Vitamin names below the RWS deficiency threshold for eaten meals. */
    private List<String> eatenDeficiencies;

    /** Day-by-day macro totals across the requested range for chart rendering. */
    private List<DailySummaryPointDto> dailyBreakdown;
}