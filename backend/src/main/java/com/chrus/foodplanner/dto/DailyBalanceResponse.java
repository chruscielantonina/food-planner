package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * Response DTO representing a user's daily energy and macronutrient balance. It compares eaten and planned meals
 * against the dietetic profile targets and shows how much is left to consume or plan.
 */
@Data
@Builder
public class DailyBalanceResponse {

    /** Day to which the balance refers. */
    private LocalDate date;

    /** True when the targets come from the user's dietetic profile, false when default values are used. */
    private boolean profileConfigured;

    /** Daily targets taken from DieteticProfile (or fallback defaults if unconfigured). */
    private MacroTotalsDto targets;

    /**
     * Sum of all planned meals for the day, whether or not they were eaten. Entries added directly in the diary
     * are left out.
     */
    private MacroTotalsDto planned;

    /** Sum of meals marked as eaten (isEaten = true). */
    private MacroTotalsDto eaten;

    /** Values remaining to be eaten on that day (targets - eaten). Negative means target exceeded. */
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