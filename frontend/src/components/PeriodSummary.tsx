import { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import { getBackendErrorMessage } from '../api/errors';
import NutritionProgressBar from './NutritionProgressBar';
import SectionNav, { type SectionNavItem } from './SectionNav';
import { isOverTarget } from '../utils/nutrition';
import type { MacroTotals } from '../types/calendar';
import type { PeriodSummaryResponse, VitaminStatus, VitaminStatusDto } from '../types/analytics';

/** Meals included in the summary: eaten or planned. */
type SummarySource = 'EATEN' | 'PLANNED';
/** Predefined date range. */
type RangePreset = 'last7' | 'last30' | 'thisWeek' | 'prevWeek' | 'thisMonth';

/** Longest date range in days, the same as the limit in the backend. */
const MAX_RANGE_DAYS = 90;

/** Predefined date ranges in display order. */
const PRESETS: RangePreset[] = ['last7', 'last30', 'thisWeek', 'prevWeek', 'thisMonth'];

/**
 * Converts a date to the `YYYY-MM-DD` format in local time.
 *
 * @param date - the date to convert
 * @returns the date as text
 */
function toDateKey(date: Date): string {
    const y = date.getFullYear();
    const m = String(date.getMonth() + 1).padStart(2, '0');
    const d = String(date.getDate()).padStart(2, '0');
    return `${y}-${m}-${d}`;
}

/**
 * Converts text in the `YYYY-MM-DD` format to a local date.
 *
 * @param dateKey - the date as text
 * @returns the date at midnight local time
 */
function parseDateKey(dateKey: string): Date {
    const [y, m, d] = dateKey.split('-').map(Number);
    return new Date(y, m - 1, d);
}

/**
 * Returns a date moved by the given number of days, without changing the original one.
 *
 * @param date - the starting date
 * @param delta - the number of days, negative to go back
 * @returns the new date
 */
function addDays(date: Date, delta: number): Date {
    const next = new Date(date);
    next.setDate(next.getDate() + delta);
    return next;
}

/**
 * Finds the Monday of the week that contains the given date.
 *
 * @param date - any day of the week
 * @returns the Monday of that week
 */
function getStartOfWeek(date: Date): Date {
    const d = new Date(date.getFullYear(), date.getMonth(), date.getDate());
    const day = d.getDay() === 0 ? 7 : d.getDay();
    return addDays(d, 1 - day);
}

/**
 * Calculates the dates of a predefined range, counted from today.
 *
 * @param preset - the predefined range
 * @returns the first and last day in the `YYYY-MM-DD` format
 */
function getPresetRange(preset: RangePreset): { from: string; to: string } {
    const today = new Date();
    switch (preset) {
        case 'last30':
            return { from: toDateKey(addDays(today, -29)), to: toDateKey(today) };
        case 'thisWeek':
            return { from: toDateKey(getStartOfWeek(today)), to: toDateKey(today) };
        case 'prevWeek': {
            const start = addDays(getStartOfWeek(today), -7);
            return { from: toDateKey(start), to: toDateKey(addDays(start, 6)) };
        }
        case 'thisMonth':
            return {
                from: toDateKey(new Date(today.getFullYear(), today.getMonth(), 1)),
                to: toDateKey(today),
            };
        case 'last7':
        default:
            return { from: toDateKey(addDays(today, -6)), to: toDateKey(today) };
    }
}

/**
 * Counts the days in a date range, including both ends.
 *
 * @param from - the first day in the `YYYY-MM-DD` format
 * @param to - the last day in the `YYYY-MM-DD` format
 * @returns the number of days, below 1 when the range is reversed
 */
function daysBetweenInclusive(from: string, to: string): number {
    const ms = parseDateKey(to).getTime() - parseDateKey(from).getTime();
    return Math.round(ms / 86_400_000) + 1;
}

/**
 * Rounds a number for display.
 *
 * @param value - the number to format
 * @param digits - the maximum number of decimal places
 * @returns the rounded number as text
 */
function formatNumber(value: number, digits = 1): string {
    const factor = 10 ** digits;
    return String(Math.round(value * factor) / factor);
}

/** CSS classes of the label and the bar for each vitamin status. */
const STATUS_CLASSES: Record<VitaminStatus, { badge: string; bar: string }> = {
    DEFICIENT: { badge: 'bg-red-100 text-red-700', bar: 'bg-red-500' },
    OPTIMAL: { badge: 'bg-emerald-100 text-emerald-800', bar: 'bg-emerald-600' },
    HIGH: { badge: 'bg-amber-100 text-amber-800', bar: 'bg-amber-500' },
};

/** Ids of the page sections, used by the side menu. */
const SECTION_IDS = {
    range: 'summary-range',
    macros: 'summary-macros',
    vitamins: 'summary-vitamins',
    daily: 'summary-daily',
} as const;

/**
 * Summary of a chosen date range. It shows the average daily calories and macronutrients, the coverage of the
 * recommended vitamin intake and a table with every day. It can be based on eaten meals from the diary or on
 * meals planned in the calendar.
 */
export default function PeriodSummary() {
    const { t, i18n } = useTranslation();
    const locale = i18n.language.startsWith('pl') ? 'pl-PL' : 'en-US';

    const [dateFrom, setDateFrom] = useState(() => getPresetRange('last7').from);
    const [dateTo, setDateTo] = useState(() => getPresetRange('last7').to);
    /** Meals the summary is based on. */
    const [source, setSource] = useState<SummarySource>('EATEN');

    const [data, setData] = useState<PeriodSummaryResponse | null>(null);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');

    /** Number of days in the chosen range. */
    const rangeDays = dateFrom && dateTo ? daysBetweenInclusive(dateFrom, dateTo) : 0;
    /** Error message for an invalid date range, or empty text. */
    const rangeError = !dateFrom || !dateTo
        ? t('summary.rangeRequired')
        : rangeDays < 1
            ? t('summary.invalidRange')
            : rangeDays > MAX_RANGE_DAYS
                ? t('summary.rangeTooLong', { max: MAX_RANGE_DAYS })
                : '';

    /** Loads the summary of the given date range. */
    const fetchSummary = useCallback(async (from: string, to: string) => {
        setLoading(true);
        setError('');
        try {
            const res = await axiosClient.get<PeriodSummaryResponse>('/analytics/period-summary', {
                params: { dateFrom: from, dateTo: to },
            });
            setData(res.data);
        } catch (err) {
            setData(null);
            setError(getBackendErrorMessage(err) ?? t('summary.loadError'));
        } finally {
            setLoading(false);
        }
    }, [t]);

    /** Loads the summary after every change of a valid date range. */
    useEffect(() => {
        if (rangeError) return;
        // eslint-disable-next-line react-hooks/set-state-in-effect
        fetchSummary(dateFrom, dateTo);
    }, [dateFrom, dateTo, rangeError, fetchSummary]);

    /** Sets the dates of a predefined range. */
    const applyPreset = (preset: RangePreset) => {
        const range = getPresetRange(preset);
        setDateFrom(range.from);
        setDateTo(range.to);
    };

    /** Predefined range that matches the chosen dates, if there is one. */
    const activePreset = PRESETS.find((p) => {
        const range = getPresetRange(p);
        return range.from === dateFrom && range.to === dateTo;
    });

    const isEaten = source === 'EATEN';
    /** Daily averages for the chosen source, or null until they are loaded. */
    const average: MacroTotals | null = data
        ? isEaten ? data.eatenDailyAverage : data.plannedDailyAverage
        : null;
    /** Number of days that have any meals. */
    const daysWithEntries = data ? (isEaten ? data.daysWithEatenMeals : data.daysWithPlannedMeals) : 0;

    /** Formats a day for the table. */
    const formatDay = (dateKey: string) =>
        new Intl.DateTimeFormat(locale, { weekday: 'short', day: 'numeric', month: 'short' }).format(
            parseDateKey(dateKey)
        );

    /** Formats a date range; a single day is shown as one date. */
    const formatRange = (from: string, to: string) => {
        const fmt = new Intl.DateTimeFormat(locale, { day: 'numeric', month: 'long', year: 'numeric' });
        return from === to ? fmt.format(parseDateKey(from)) : `${fmt.format(parseDateKey(from))} – ${fmt.format(parseDateKey(to))}`;
    };

    /** Returns the translated name of a vitamin. */
    const vitaminLabel = (vit: VitaminStatusDto) =>
        t(`summary.vitaminNames.${vit.code}`, { defaultValue: vit.name });

    /** True when there are results to show. */
    const showResults = Boolean(data && average && !rangeError);
    /** Sections listed in the side menu. */
    const navSections: SectionNavItem[] = [
        { id: SECTION_IDS.range, label: t('summary.navRange') },
        ...(showResults
            ? [
                { id: SECTION_IDS.macros, label: t('summary.macrosTitle') },
                { id: SECTION_IDS.vitamins, label: t('summary.navVitamins') },
                { id: SECTION_IDS.daily, label: t('summary.dailyTitle') },
            ]
            : []),
    ];

    return (
        <div className="max-w-4xl lg:max-w-[69rem] mx-auto mt-4 mb-10 flex flex-col gap-4">
            <Link
                to="/profile"
                className="inline-flex items-center gap-1.5 text-sm font-medium text-emerald-700 hover:text-emerald-900 w-fit"
            >
                {t('account.back')}
            </Link>

            <div className="flex items-start gap-8">
                <SectionNav sections={navSections} className="w-44 shrink-0" />

                <div className="flex-1 min-w-0 flex flex-col gap-4">
                    <div
                        id={SECTION_IDS.range}
                        className="scroll-mt-6 bg-white rounded-2xl shadow-sm border border-gray-200 p-5 flex flex-col gap-4"
                    >
                        <div>
                            <h2 className="text-2xl font-bold text-emerald-600">{t('summary.title')}</h2>
                            <p className="text-sm text-gray-500 mt-1">{t('summary.description')}</p>
                        </div>

                        <div className="flex flex-wrap items-end gap-3">
                            <label className="flex flex-col gap-1">
                                <span className="text-xs font-bold text-gray-600">{t('summary.from')}</span>
                                <input
                                    type="date"
                                    value={dateFrom}
                                    max={dateTo || undefined}
                                    onChange={(e) => setDateFrom(e.target.value)}
                                    className="border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                />
                            </label>
                            <label className="flex flex-col gap-1">
                                <span className="text-xs font-bold text-gray-600">{t('summary.to')}</span>
                                <input
                                    type="date"
                                    value={dateTo}
                                    min={dateFrom || undefined}
                                    onChange={(e) => setDateTo(e.target.value)}
                                    className="border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                />
                            </label>
                            <div className="flex flex-wrap gap-1.5">
                                {PRESETS.map((preset) => (
                                    <button
                                        key={preset}
                                        type="button"
                                        onClick={() => applyPreset(preset)}
                                        className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition cursor-pointer ${
                                            activePreset === preset
                                                ? 'bg-emerald-600 text-white'
                                                : 'bg-gray-100 text-gray-700 hover:bg-gray-200'
                                        }`}
                                    >
                                        {t(`summary.presets.${preset}`)}
                                    </button>
                                ))}
                            </div>
                        </div>

                        <div className="grid grid-cols-2 gap-2 bg-gray-100 p-1 rounded-lg max-w-md">
                            {(['EATEN', 'PLANNED'] as SummarySource[]).map((s) => (
                                <button
                                    key={s}
                                    type="button"
                                    onClick={() => setSource(s)}
                                    className={`py-2 rounded-md text-sm font-semibold transition cursor-pointer ${
                                        source === s
                                            ? 'bg-white text-emerald-700 shadow-sm'
                                            : 'text-gray-600 hover:text-gray-800'
                                    }`}
                                >
                                    {s === 'EATEN' ? t('summary.sourceEaten') : t('summary.sourcePlanned')}
                                </button>
                            ))}
                        </div>
                        <p className="text-xs text-gray-500 -mt-2">
                            {isEaten ? t('summary.sourceEatenHint') : t('summary.sourcePlannedHint')}
                        </p>

                        {rangeError && <p className="text-sm text-red-600">{rangeError}</p>}
                    </div>

                    {error && (
                        <p className="text-red-600 text-sm bg-red-50 border border-red-200 rounded-xl p-3">{error}</p>
                    )}

                    {loading && !data && (
                        <p className="text-sm text-gray-500 text-center py-6">{t('common.loading')}</p>
                    )}

                    {showResults && data && average && (
                        <div className={`flex flex-col gap-4 transition-opacity ${loading ? 'opacity-60' : ''}`}>
                            <div
                                id={SECTION_IDS.macros}
                                className="scroll-mt-6 bg-white rounded-2xl shadow-sm border border-gray-200 p-5 flex flex-col gap-4"
                            >
                                <div className="flex flex-wrap items-baseline justify-between gap-2">
                                    <h3 className="text-lg font-bold text-gray-800">{t('summary.macrosTitle')}</h3>
                                    <span className="text-xs text-gray-500">{formatRange(data.dateFrom, data.dateTo)}</span>
                                </div>

                                <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                                    <div className="rounded-xl bg-gray-50 border border-gray-100 p-3">
                                        <div className="text-xs text-gray-500">{t('summary.daysInRange')}</div>
                                        <div className="text-xl font-bold text-gray-800">{data.totalDays}</div>
                                    </div>
                                    <div className="rounded-xl bg-gray-50 border border-gray-100 p-3">
                                        <div className="text-xs text-gray-500">
                                            {isEaten ? t('summary.daysWithEaten') : t('summary.daysWithPlanned')}
                                        </div>
                                        <div className="text-xl font-bold text-gray-800">
                                            {daysWithEntries}
                                            <span className="text-sm font-normal text-gray-500"> / {data.totalDays}</span>
                                        </div>
                                    </div>
                                    <div className="rounded-xl bg-gray-50 border border-gray-100 p-3">
                                        <div className="text-xs text-gray-500">{t('summary.avgCalories')}</div>
                                        <div
                                            className={`text-xl font-bold ${
                                                isOverTarget(average.calories, data.dailyTargets.calories)
                                                    ? 'text-red-600'
                                                    : 'text-emerald-700'
                                            }`}
                                        >
                                            {Math.round(average.calories)} kcal
                                        </div>
                                    </div>
                                </div>

                                {daysWithEntries === 0 ? (
                                    <p className="text-sm text-gray-400 italic">
                                        {isEaten ? t('summary.noEatenData') : t('summary.noPlannedData')}
                                    </p>
                                ) : (
                                    <>
                                        <p className="text-xs text-gray-500">
                                            {t('summary.averageHint', { days: data.totalDays })}
                                        </p>
                                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-x-6 gap-y-3">
                                            <NutritionProgressBar
                                                label={t('diary.calories')}
                                                value={average.calories}
                                                target={data.dailyTargets.calories}
                                                unit="kcal"
                                                barClassName="bg-emerald-600"
                                            />
                                            <NutritionProgressBar
                                                label={t('diary.protein')}
                                                value={average.protein}
                                                target={data.dailyTargets.protein}
                                                unit="g"
                                                barClassName="bg-protein-500"
                                            />
                                            <NutritionProgressBar
                                                label={t('diary.fat')}
                                                value={average.fats}
                                                target={data.dailyTargets.fats}
                                                unit="g"
                                                barClassName="bg-fat-500"
                                            />
                                            <NutritionProgressBar
                                                label={t('diary.carbs')}
                                                value={average.carbs}
                                                target={data.dailyTargets.carbs}
                                                unit="g"
                                                barClassName="bg-carbs-500"
                                            />
                                        </div>
                                    </>
                                )}

                                {!data.profileConfigured && (
                                    <p className="text-xs text-amber-700 bg-amber-50 border border-amber-200 rounded-lg p-2">
                                        {t('summary.noProfile')}
                                    </p>
                                )}
                            </div>

                            <div
                                id={SECTION_IDS.vitamins}
                                className="scroll-mt-6 bg-white rounded-2xl shadow-sm border border-gray-200 p-5 flex flex-col gap-3"
                            >
                                <div>
                                    <h3 className="text-lg font-bold text-gray-800">{t('summary.vitaminsTitle')}</h3>
                                    <p className="text-xs text-gray-500 mt-0.5">{t('summary.vitaminsHint')}</p>
                                </div>

                                <div className="flex flex-col divide-y divide-gray-100">
                                    {data.vitamins.map((vit) => {
                                        const percent = isEaten ? vit.eatenRwsPercent : vit.plannedRwsPercent;
                                        const avg = isEaten ? vit.eatenDailyAverage : vit.plannedDailyAverage;
                                        const status = isEaten ? vit.eatenStatus : vit.plannedStatus;
                                        const classes = STATUS_CLASSES[status] ?? STATUS_CLASSES.OPTIMAL;
                                        return (
                                            <div key={vit.code} className="py-2.5 flex flex-col gap-1.5">
                                                <div className="flex flex-wrap items-center justify-between gap-2 text-sm">
                                                    <span className="font-semibold text-gray-800">{vitaminLabel(vit)}</span>
                                                    <span className="flex items-center gap-2 text-xs text-gray-600">
                                                        <span>
                                                            {formatNumber(avg)} / {formatNumber(vit.dailyTarget)} {vit.unit}
                                                        </span>
                                                        <span className="font-bold text-gray-800">{Math.round(percent)}%</span>
                                                        <span className={`px-2 py-0.5 rounded-full font-semibold ${classes.badge}`}>
                                                            {t(`summary.status.${status}`)}
                                                        </span>
                                                    </span>
                                                </div>
                                                <div className="w-full h-1.5 bg-gray-200 rounded-full overflow-hidden">
                                                    <div
                                                        className={`h-full ${classes.bar}`}
                                                        style={{ width: `${Math.min(100, Math.max(0, percent))}%` }}
                                                    />
                                                </div>
                                            </div>
                                        );
                                    })}
                                </div>
                            </div>

                            <div
                                id={SECTION_IDS.daily}
                                className="scroll-mt-6 bg-white rounded-2xl shadow-sm border border-gray-200 p-5 flex flex-col gap-3"
                            >
                                <h3 className="text-lg font-bold text-gray-800">{t('summary.dailyTitle')}</h3>
                                <div className="overflow-x-auto">
                                    <table className="w-full text-sm">
                                        <thead>
                                        <tr className="text-left text-xs text-gray-500 border-b border-gray-200">
                                            <th className="py-2 pr-2 sm:pr-3 font-semibold">{t('summary.day')}</th>
                                            <th className="py-2 px-2 sm:px-3 font-semibold text-right">kcal</th>
                                            <th className="py-2 px-2 sm:px-3 font-semibold text-right">{t('macros.proteinShort')}</th>
                                            <th className="py-2 px-2 sm:px-3 font-semibold text-right">{t('macros.fatShort')}</th>
                                            <th className="py-2 px-2 sm:px-3 font-semibold text-right">{t('macros.carbsShort')}</th>
                                            <th className="py-2 pl-2 sm:pl-3 font-semibold text-right">{t('summary.entries')}</th>
                                        </tr>
                                        </thead>
                                        <tbody>
                                        {data.dailyBreakdown.map((day) => {
                                            const macros = isEaten ? day.eaten : day.planned;
                                            const count = isEaten ? day.eatenMealsCount : day.plannedMealsCount;
                                            const over = isOverTarget(macros.calories, data.dailyTargets.calories);
                                            return (
                                                <tr
                                                    key={day.date}
                                                    className={`border-b border-gray-100 last:border-0 ${
                                                        count === 0 ? 'text-gray-400' : 'text-gray-700'
                                                    }`}
                                                >
                                                    <td className="py-2 pr-2 sm:pr-3 whitespace-nowrap">{formatDay(day.date)}</td>
                                                    <td
                                                        className={`py-2 px-2 sm:px-3 text-right font-semibold ${
                                                            over ? 'text-red-600' : ''
                                                        }`}
                                                    >
                                                        {Math.round(macros.calories)}
                                                    </td>
                                                    <td className="py-2 px-2 sm:px-3 text-right">{formatNumber(macros.protein)}</td>
                                                    <td className="py-2 px-2 sm:px-3 text-right">{formatNumber(macros.fats)}</td>
                                                    <td className="py-2 px-2 sm:px-3 text-right">{formatNumber(macros.carbs)}</td>
                                                    <td className="py-2 pl-2 sm:pl-3 text-right">{count}</td>
                                                </tr>
                                            );
                                        })}
                                        </tbody>
                                    </table>
                                </div>
                            </div>
                        </div>
                    )}
                </div>
            </div>
        </div>
    );
}
