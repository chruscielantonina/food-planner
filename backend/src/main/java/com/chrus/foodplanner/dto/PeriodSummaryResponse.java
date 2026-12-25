package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * Response DTO providing a period nutritional summary, including average daily calories and macronutrients,
 * vitamin RWS coverage, deficiency alerts, and a day-by-day breakdown.
 * The values are given separately for planned and eaten meals.
 */
@Data
@Builder
public class PeriodSummaryResponse {

    /** First day of the period. */
    private LocalDate dateFrom;

    /** Last day of the period. */
    private LocalDate dateTo;

    /** Number of days in the period. */
    private int totalDays;

    /** Number of days with at least one planned meal. */
    private int daysWithPlannedMeals;

    /** Number of days with at least one eaten meal. */
    private int daysWithEatenMeals;

    /** True when the targets come from the user's dietetic profile, false when default values are used. */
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