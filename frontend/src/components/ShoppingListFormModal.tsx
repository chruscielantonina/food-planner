import { useState, useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import { getBackendErrorMessage } from '../api/errors';
import type { ScheduledMealResponse } from '../types/calendar';
import {
    buildDefaultListName,
    type ShoppingListCreateRequest,
    type ShoppingListGenerateRequest,
    type ShoppingListResponse,
} from '../types/shoppingList';

/** Type of the new list: generated from the meal plan or empty. */
export type ShoppingListFormMode = 'generate' | 'manual';

/** Properties of the new shopping list form. */
interface ShoppingListFormModalProps {
    /** Type of the list, set by the button that opened the window. */
    mode: ShoppingListFormMode;
    /** Closes the form without creating a list. */
    onClose: () => void;
    /** Called with the created list and its type. */
    onCreated: (list: ShoppingListResponse, mode: ShoppingListFormMode) => void;
}

/** Predefined date range. */
type RangePreset = 'today' | 'tomorrow' | 'thisWeek' | 'next7' | 'nextWeek';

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
 * Returns a date moved by the given number of days, without changing the original one.
 *
 * @param date - the starting date
 * @param delta - the number of days, negative to go back
 * @returns the new date
 */
function addDays(date: Date, delta: number): Date {
    const copy = new Date(date);
    copy.setDate(copy.getDate() + delta);
    return copy;
}

/**
 * Finds the Monday of the week that contains the given date.
 *
 * @param date - any day of the week
 * @returns the Monday of that week
 */
function getStartOfWeek(date: Date): Date {
    const copy = new Date(date.getFullYear(), date.getMonth(), date.getDate());
    const day = copy.getDay();
    copy.setDate(copy.getDate() - (day === 0 ? 6 : day - 1));
    return copy;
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
        case 'today':
            return { from: toDateKey(today), to: toDateKey(today) };
        case 'tomorrow': {
            const tomorrow = addDays(today, 1);
            return { from: toDateKey(tomorrow), to: toDateKey(tomorrow) };
        }
        case 'thisWeek': {
            const start = getStartOfWeek(today);
            return { from: toDateKey(today), to: toDateKey(addDays(start, 6)) };
        }
        case 'nextWeek': {
            const start = addDays(getStartOfWeek(today), 7);
            return { from: toDateKey(start), to: toDateKey(addDays(start, 6)) };
        }
        case 'next7':
        default:
            return { from: toDateKey(today), to: toDateKey(addDays(today, 6)) };
    }
}

/** Predefined date ranges in display order. */
const PRESETS: RangePreset[] = ['today', 'tomorrow', 'thisWeek', 'next7', 'nextWeek'];

/**
 * Window for creating a shopping list. A list can be generated from the meals planned in a date range,
 * optionally reduced by the products from the pantry, or created empty. The name is optional and by default
 * comes from the dates.
 */
export default function ShoppingListFormModal({
                                                  mode,
                                                  onClose,
                                                  onCreated,
                                              }: ShoppingListFormModalProps) {
    const { t } = useTranslation();

    const initialRange = getPresetRange(mode === 'generate' ? 'next7' : 'today');

    const [dateFrom, setDateFrom] = useState(initialRange.from);
    const [dateTo, setDateTo] = useState(initialRange.to);
    /** True when the user adds a date range to an empty list. */
    const [useDates, setUseDates] = useState(false);
    /** True when the list has a date range. */
    const datesActive = mode === 'generate' || useDates;
    const [name, setName] = useState('');
    /** True when products from the pantry are subtracted from the list. */
    const [subtractPantry, setSubtractPantry] = useState(true);

    /** Number of meals planned in the range, or null when it is unknown or loading. */
    const [plannedCount, setPlannedCount] = useState<number | null>(null);
    /** Number of days in the range that have planned meals. */
    const [plannedDays, setPlannedDays] = useState<number>(0);

    const [submitting, setSubmitting] = useState(false);
    const [error, setError] = useState('');

    /** True when the end date is before the start date. */
    const rangeInvalid = datesActive && Boolean(dateFrom && dateTo && dateFrom > dateTo);
    const todayLabel = buildDefaultListName(initialRange.from, initialRange.from);
    /** Name used when the user does not enter one. */
    const defaultName = datesActive
        ? buildDefaultListName(dateFrom, dateTo || dateFrom)
        : t('shoppingList.form.undatedDefaultName', { date: todayLabel });

    /**
     * Counts the planned meals in the range, so the user knows if there is anything to generate. Food added
     * directly in the diary is not counted.
     */
    useEffect(() => {
        if (mode !== 'generate' || !dateFrom || !dateTo || dateFrom > dateTo) {
            return;
        }
        let cancelled = false;
        const timer = window.setTimeout(async () => {
            try {
                const response = await axiosClient.get<ScheduledMealResponse[]>('/schedule', {
                    params: { from: dateFrom, to: dateTo },
                });
                if (cancelled) return;
                const planned = response.data.filter((m) => !m.addedInDiary);
                setPlannedCount(planned.length);
                setPlannedDays(new Set(planned.map((m) => m.scheduledDate)).size);
            } catch {
                if (!cancelled) setPlannedCount(null);
            }
        }, 250);
        return () => {
            cancelled = true;
            window.clearTimeout(timer);
        };
    }, [mode, dateFrom, dateTo]);

    /** Sets the dates of a predefined range. */
    const applyPreset = (preset: RangePreset) => {
        const range = getPresetRange(preset);
        setPlannedCount(null);
        setDateFrom(range.from);
        setDateTo(range.to);
    };

    /**
     * Validates the form and creates the list. For an empty list without dates the default name is sent from
     * here, so that it follows the interface language.
     */
    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');

        if (datesActive && (!dateFrom || (mode === 'generate' && !dateTo))) {
            setError(t('shoppingList.form.datesRequired'));
            return;
        }
        if (rangeInvalid) {
            setError(t('shoppingList.form.invalidRange'));
            return;
        }

        const trimmedName = name.trim();

        setSubmitting(true);
        try {
            if (mode === 'generate') {
                const payload: ShoppingListGenerateRequest = {
                    name: trimmedName || null,
                    dateFrom,
                    dateTo,
                    subtractPantry,
                };
                const response = await axiosClient.post<ShoppingListResponse>(
                    '/shopping-lists/generate',
                    payload
                );
                onCreated(response.data, 'generate');
            } else {
                const payload: ShoppingListCreateRequest = datesActive
                    ? { name: trimmedName || null, dateFrom, dateTo: dateTo || dateFrom }
                    : { name: trimmedName || defaultName, dateFrom: null, dateTo: null };
                const response = await axiosClient.post<ShoppingListResponse>(
                    '/shopping-lists',
                    payload
                );
                onCreated(response.data, 'manual');
            }
        } catch (err) {
            setError(getBackendErrorMessage(err) ?? t('shoppingList.form.saveError'));
        } finally {
            setSubmitting(false);
        }
    };

    /** Renders the information about the number of planned meals. */
    const renderPlannedInfo = () => {
        if (mode !== 'generate' || rangeInvalid) return null;
        if (plannedCount === null) {
            return <p className="text-xs text-gray-400">{t('shoppingList.form.checkingPlan')}</p>;
        }
        if (plannedCount === 0) {
            return (
                <p className="text-xs text-amber-800 bg-amber-50 border border-amber-200 rounded-lg px-3 py-2">
                    {t('shoppingList.form.noPlannedMeals')}
                </p>
            );
        }
        return (
            <p className="text-xs text-emerald-800 bg-emerald-50 border border-emerald-200 rounded-lg px-3 py-2">
                {t('shoppingList.form.plannedMeals', { count: plannedCount, days: plannedDays })}
            </p>
        );
    };

    return (
        <div
            onClick={onClose}
            className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4"
        >
            <div
                onClick={(e) => e.stopPropagation()}
                className="bg-white rounded-xl shadow-xl w-full max-w-xl max-h-[85vh] flex flex-col overflow-hidden"
            >
                <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between gap-3 shrink-0">
                    <h3 className="text-xl font-bold text-gray-800">
                        {mode === 'generate'
                            ? t('shoppingList.form.generateTitle')
                            : t('shoppingList.form.manualTitle')}
                    </h3>
                    <button
                        type="button"
                        onClick={onClose}
                        aria-label={t('common.cancel')}
                        className="text-gray-400 hover:text-gray-700 text-2xl leading-none px-2 cursor-pointer"
                    >
                        ×
                    </button>
                </div>

                <form
                    onSubmit={handleSubmit}
                    className="px-6 py-5 flex-1 overflow-y-auto flex flex-col gap-4"
                >
                    {error && <p className="text-red-500 text-sm">{error}</p>}

                    {mode === 'generate' && (
                        <p className="text-xs text-gray-500">{t('shoppingList.form.generateHint')}</p>
                    )}

                    {mode === 'manual' && (
                        <label className="flex items-start gap-2.5 p-3 bg-gray-50 border border-gray-200 rounded-lg cursor-pointer">
                            <input
                                type="checkbox"
                                checked={useDates}
                                onChange={(e) => {
                                    setUseDates(e.target.checked);
                                    setError('');
                                }}
                                className="mt-0.5 accent-emerald-600 cursor-pointer"
                            />
                            <span className="flex flex-col gap-0.5">
                                <span className="text-sm font-semibold text-gray-800">
                                    {t('shoppingList.form.useDates')}
                                </span>
                                <span className="text-xs text-gray-500">
                                    {t('shoppingList.form.useDatesHint')}
                                </span>
                            </span>
                        </label>
                    )}

                    {datesActive && (
                        <div>
                            {mode === 'generate' && (
                                <label className="block text-xs font-bold text-gray-600 uppercase tracking-wide mb-1.5">
                                    {t('shoppingList.form.rangeLabel')}
                                </label>
                            )}
                            <div className="grid grid-cols-2 gap-3">
                                <div>
                                    <span className="block text-xs text-gray-500 mb-1">
                                        {t('shoppingList.form.from')}
                                    </span>
                                    <input
                                        type="date"
                                        value={dateFrom}
                                        onChange={(e) => {
                                            setPlannedCount(null);
                                            setDateFrom(e.target.value);
                                        }}
                                        className="w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                        required
                                    />
                                </div>
                                <div>
                                    <span className="block text-xs text-gray-500 mb-1">
                                        {t('shoppingList.form.to')}
                                    </span>
                                    <input
                                        type="date"
                                        value={dateTo}
                                        min={dateFrom || undefined}
                                        onChange={(e) => {
                                            setPlannedCount(null);
                                            setDateTo(e.target.value);
                                        }}
                                        className={`w-full border p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500 ${
                                            rangeInvalid ? 'border-red-400' : 'border-gray-300'
                                        }`}
                                        required={mode === 'generate'}
                                    />
                                </div>
                            </div>
                            <div className="flex flex-wrap gap-1.5 mt-2">
                                {PRESETS.map((preset) => (
                                    <button
                                        key={preset}
                                        type="button"
                                        onClick={() => applyPreset(preset)}
                                        className="text-xs px-2.5 py-1 rounded border bg-gray-50 border-gray-200 text-gray-600 hover:border-emerald-400 hover:text-emerald-700 transition cursor-pointer"
                                    >
                                        {t(`shoppingList.form.presets.${preset}`)}
                                    </button>
                                ))}
                            </div>
                            {rangeInvalid && (
                                <p className="text-xs text-red-500 mt-1">{t('shoppingList.form.invalidRange')}</p>
                            )}
                        </div>
                    )}

                    {renderPlannedInfo()}

                    <div>
                        <label className="block text-xs font-bold text-gray-600 uppercase tracking-wide mb-1.5">
                            {t('shoppingList.form.nameLabel')}
                        </label>
                        <input
                            type="text"
                            maxLength={100}
                            placeholder={defaultName}
                            value={name}
                            onChange={(e) => setName(e.target.value)}
                            className="w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                        />
                        <p className="text-xs text-gray-400 mt-1">
                            {t('shoppingList.form.nameHint', { name: defaultName })}
                        </p>
                    </div>

                    {mode === 'generate' && (
                        <label className="flex items-start gap-2.5 p-3 bg-gray-50 border border-gray-200 rounded-lg cursor-pointer">
                            <input
                                type="checkbox"
                                checked={subtractPantry}
                                onChange={(e) => setSubtractPantry(e.target.checked)}
                                className="mt-0.5 accent-emerald-600 cursor-pointer"
                            />
                            <span className="flex flex-col gap-0.5">
                                <span className="text-sm font-semibold text-gray-800">
                                    {t('shoppingList.form.subtractPantry')}
                                </span>
                                <span className="text-xs text-gray-500">
                                    {t('shoppingList.form.subtractPantryHint')}
                                </span>
                            </span>
                        </label>
                    )}

                    <div className="flex justify-end gap-2 pt-3 border-t border-gray-100 mt-auto">
                        <button
                            type="button"
                            onClick={onClose}
                            className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-200 hover:bg-gray-300 transition cursor-pointer"
                        >
                            {t('common.cancel')}
                        </button>
                        <button
                            type="submit"
                            disabled={submitting || rangeInvalid}
                            className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition disabled:opacity-50 cursor-pointer"
                        >
                            {submitting
                                ? t('common.loading')
                                : mode === 'generate'
                                    ? t('shoppingList.form.generateSubmit')
                                    : t('shoppingList.form.manualSubmit')}
                        </button>
                    </div>
                </form>
            </div>
        </div>
    );
}
