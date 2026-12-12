import type { MacroTotals } from './calendar';

export type VitaminStatus = 'DEFICIENT' | 'OPTIMAL' | 'HIGH';

export interface VitaminStatusDto {
    code: string;
    name: string;
    unit: string;
    dailyTarget: number;
    periodTarget: number;
    plannedTotal: number;
    eatenTotal: number;
    plannedDailyAverage: number;
    eatenDailyAverage: number;
    plannedRwsPercent: number;
    eatenRwsPercent: number;
    plannedDeficient: boolean;
    eatenDeficient: boolean;
    plannedStatus: VitaminStatus;
    eatenStatus: VitaminStatus;
}

export interface DailySummaryPointDto {
    date: string;
    plannedMealsCount: number;
    eatenMealsCount: number;
    planned: MacroTotals;
    eaten: MacroTotals;
}

export interface PeriodSummaryResponse {
    dateFrom: string;
    dateTo: string;
    totalDays: number;
    daysWithPlannedMeals: number;
    daysWithEatenMeals: number;
    profileConfigured: boolean;
    dailyTargets: MacroTotals;
    plannedTotals: MacroTotals;
    eatenTotals: MacroTotals;
    plannedDailyAverage: MacroTotals;
    eatenDailyAverage: MacroTotals;
    plannedTargetPercent: MacroTotals;
    eatenTargetPercent: MacroTotals;
    vitamins: VitaminStatusDto[];
    plannedDeficiencies: string[];
    eatenDeficiencies: string[];
    dailyBreakdown: DailySummaryPointDto[];
}