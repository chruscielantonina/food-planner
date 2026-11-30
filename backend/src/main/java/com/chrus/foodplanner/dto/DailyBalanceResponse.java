package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * Response DTO representing a user's daily energy and macronutrient balance,
 * comparing eaten and planned meals against dietetic profile targets along with
 * remaining-to-consume indicators.
 */
@Data
@Builder
public class DailyBalanceResponse {
    private LocalDate date;
    private boolean profileConfigured;

    /** Daily targets taken from DieteticProfile (or fallback defaults if unconfigured). */
    private MacroTotalsDto targets;

    /** Sum of all scheduled meals for the day (both eaten and not yet eaten). */
    private MacroTotalsDto planned;

    /** Sum of meals marked as eaten (isEaten = true). */
    private MacroTotalsDto eaten;

    /** Remaining values to consume today (targets - eaten). Negative means target exceeded. */
    private MacroTotalsDto remainingToEat;

    /** Unallocated daily budget relative to all planned meals (targets - planned). */
    private MacroTotalsDto remainingToPlan;

    /** Percentage of daily targets already consumed (eaten / targets * 100). */
    private MacroTotalsDto eatenPercent;

    /** Percentage of daily targets covered by the planned schedule (planned / targets * 100). */
    private MacroTotalsDto plannedPercent;

    /** Per-meal nutritional breakdown for the selected date. */
    private List<ScheduledMealResponse> meals;
}