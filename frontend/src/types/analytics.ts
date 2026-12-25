import type { MacroTotals } from './calendar';

/** Assessment of vitamin intake: below 80% of the target, from 80% to 150%, or above 150%. */
export type VitaminStatus = 'DEFICIENT' | 'OPTIMAL' | 'HIGH';

/**
 * Intake of one vitamin compared with the recommended daily intake (RWS). Planned and eaten meals are assessed
 * separately.
 */
export interface VitaminStatusDto {
    /** Technical code of the vitamin, e.g. `VITAMIN_A`. */
    code: string;
    /** Polish name of the vitamin. */
    name: string;
    /** Unit of the amounts. */
    unit: string;
    /** Recommended daily intake. */
    dailyTarget: number;
    /** Recommended intake for the whole period. */
    periodTarget: number;
    /** Total amount in all planned meals. */
    plannedTotal: number;
    /** Total amount in all eaten meals. */
    eatenTotal: number;
    /** Average daily amount in planned meals. */
    plannedDailyAverage: number;
    /** Average daily amount in eaten meals. */
    eatenDailyAverage: number;
    /** Percentage of the target covered by planned meals. */
    plannedRwsPercent: number;
    /** Percentage of the target covered by eaten meals. */
    eatenRwsPercent: number;
    /** True when planned meals cover less than 80% of the target. */
    plannedDeficient: boolean;
    /** True when eaten meals cover less than 80% of the target. */
    eatenDeficient: boolean;
    /** Assessment of the planned intake. */
    plannedStatus: VitaminStatus;
    /** Assessment of the eaten intake. */
    eatenStatus: VitaminStatus;
}

/**
 * Totals of a single day in the period summary. Days without meals are included too, with values equal to zero.
 */
export interface DailySummaryPointDto {
    /** Day in the `YYYY-MM-DD` format. */
    date: string;
    /** Number of planned entries. */
    plannedMealsCount: number;
    /** Number of eaten entries. */
    eatenMealsCount: number;
    /** Totals of the planned entries. */
    planned: MacroTotals;
    /** Totals of the eaten entries. */
    eaten: MacroTotals;
}

/**
 * Nutrition summary of a date range. It contains the averages of calories and macronutrients, the vitamin
 * intake and the totals of every day. All values are given separately for planned and eaten meals.
 */
export interface PeriodSummaryResponse {
    /** First day of the period in the `YYYY-MM-DD` format. */
    dateFrom: string;
    /** Last day of the period in the `YYYY-MM-DD` format. */
    dateTo: string;
    /** Number of days in the period. */
    totalDays: number;
    /** Number of days with at least one planned meal. */
    daysWithPlannedMeals: number;
    /** Number of days with at least one eaten meal. */
    daysWithEatenMeals: number;
    /** True when the targets come from the user's profile, false when default ones are used. */
    profileConfigured: boolean;
    /** Daily targets for calories and macronutrients. */
    dailyTargets: MacroTotals;
    /** Totals of all planned meals. */
    plannedTotals: MacroTotals;
    /** Totals of all eaten meals. */
    eatenTotals: MacroTotals;
    /** Daily average of planned meals, counted over all days of the period. */
    plannedDailyAverage: MacroTotals;
    /** Daily average of eaten meals, counted over all days of the period. */
    eatenDailyAverage: MacroTotals;
    /** Average percentage of the daily targets covered by planned meals. */
    plannedTargetPercent: MacroTotals;
    /** Average percentage of the daily targets covered by eaten meals. */
    eatenTargetPercent: MacroTotals;
    /** Intake of each tracked vitamin. */
    vitamins: VitaminStatusDto[];
    /** Names of the vitamins that are too low in planned meals. */
    plannedDeficiencies: string[];
    /** Names of the vitamins that are too low in eaten meals. */
    eatenDeficiencies: string[];
    /** Totals of every day in the period. */
    dailyBreakdown: DailySummaryPointDto[];
}