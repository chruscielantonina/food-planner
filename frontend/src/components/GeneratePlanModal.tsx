import { useContext, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import { getBackendErrorMessage } from '../api/errors';
import { AuthContext } from '../context/AuthContext';
import type { Meal } from '../types/meal';
import {
    MEAL_SOURCES,
    countMealsBySource,
    loadPreferredMealSource,
    savePreferredMealSource,
    translateBackendMessage,
} from '../utils/mealSource';
import type { MealType } from '../types/diary';
import type {
    GeneratedPlanResponse,
    MealPlanGenerateRequest,
    MealSource,
} from '../types/calendar';

/** All meal types in the order of the day. */
const ALL_MEAL_TYPES: MealType[] = [
    'BREAKFAST',
    'SECOND_BREAKFAST',
    'LUNCH',
    'SNACK',
    'DINNER',
];

/**
 * Options used to generate a plan. The calendar keeps them to approve the plan and to regenerate single days.
 */
export interface GenerationOptionsSnapshot {
    /** Meal types included in the plan. */
    mealTypes: MealType[];
    /** Set of meals the plan is built from. */
    mealSource: MealSource;
    /** True when portions are adjusted to the calorie target. */
    autoScaleServings: boolean;
    /** Fixed number of portions, used when they are not adjusted. */
    servingsPerMeal: number;
    /** True when meals made of products from the pantry are preferred. */
    prioritizePantry: boolean;
    /** Allowed deviation from the calorie target, in percent. */
    calorieTolerancePercent: number;
    /** True when the plan replaces the meals already scheduled. */
    overwriteExisting: boolean;
}

/** Lowest allowed calorie tolerance in percent, the same as in the backend validation. */
const MIN_TOLERANCE = 1;
/** Highest allowed calorie tolerance in percent, the same as in the backend validation. */
const MAX_TOLERANCE = 20;

/** Properties of the plan generator window. */
interface GeneratePlanModalProps {
    /** First day of the plan suggested at the start, in the `YYYY-MM-DD` format. */
    initialDate: string;
    /** Meal types selected at the start. */
    defaultMealTypes: MealType[];
    /** Closes the window without generating a plan. */
    onClose: () => void;
    /** Called with the generated plan and the options used to create it. */
    onGenerated: (plan: GeneratedPlanResponse, options: GenerationOptionsSnapshot) => void;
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
 * Moves a date by the given number of days.
 *
 * @param dateKey - the date in the `YYYY-MM-DD` format
 * @param days - the number of days to add
 * @returns the new date in the same format
 */
function addDaysToKey(dateKey: string, days: number): string {
    const d = parseDateKey(dateKey);
    d.setDate(d.getDate() + days);
    return toDateKey(d);
}

/**
 * Window with the options of the meal plan generator. The user chooses the date range, the source of meals, the
 * meal types, the calorie tolerance and the use of products from the pantry. The generated plan is not saved
 * here, but passed to the calendar as a preview.
 */
export default function GeneratePlanModal({
                                              initialDate,
                                              defaultMealTypes,
                                              onClose,
                                              onGenerated,
                                          }: GeneratePlanModalProps) {
    const { t } = useTranslation();
    const authContext = useContext(AuthContext);
    const currentUserId = authContext?.user?.id;

    const [dateFrom, setDateFrom] = useState(initialDate);
    const [dateTo, setDateTo] = useState(addDaysToKey(initialDate, 6));
    const [selectedMealTypes, setSelectedMealTypes] = useState<MealType[]>(
        defaultMealTypes.length > 0 ? defaultMealTypes : ['BREAKFAST', 'LUNCH', 'DINNER']
    );
    const [mealSource, setMealSource] = useState<MealSource>(loadPreferredMealSource);
    /** Number of available meals for each source, or null when unknown. */
    const [sourceCounts, setSourceCounts] = useState<Record<MealSource, number> | null>(null);
    const [overwriteExisting, setOverwriteExisting] = useState(false);
    const [prioritizePantry, setPrioritizePantry] = useState(true);
    const [autoScaleServings, setAutoScaleServings] = useState(true);
    const [servingsPerMeal, setServingsPerMeal] = useState('1');
    const [calorieTolerancePercent, setCalorieTolerancePercent] = useState('5');
    const [dieteticGoal, setDieteticGoal] = useState<string | null>(null);
    const [targetCalories, setTargetCalories] = useState<number | null>(null);

    const [generating, setGenerating] = useState(false);
    const [error, setError] = useState('');

    /** Loads the goal and the calorie target, needed to describe the tolerance range. */
    useEffect(() => {
        let cancelled = false;
        axiosClient
            .get<{ dieteticGoal: string; targetCalories: number }>('/profile/me')
            .then((res) => {
                if (cancelled) return;
                setDieteticGoal(res.data.dieteticGoal);
                setTargetCalories(res.data.targetCalories > 0 ? res.data.targetCalories : null);
            })
            .catch(() => {
                if (cancelled) return;
                setDieteticGoal(null);
                setTargetCalories(null);
            });
        return () => {
            cancelled = true;
        };
    }, []);

    /** Translation key of the range description, which depends on the goal of the diet. */
    const toleranceRangeKey =
        dieteticGoal === 'LOSE_WEIGHT'
            ? 'calendar.generate.toleranceRangeLose'
            : dieteticGoal === 'GAIN_WEIGHT'
                ? 'calendar.generate.toleranceRangeGain'
                : 'calendar.generate.toleranceRange';

    const parsedTolerance = parseInt(calorieTolerancePercent, 10);
    /** True when the typed tolerance is within the allowed limits. */
    const toleranceValid =
        !Number.isNaN(parsedTolerance) && parsedTolerance >= MIN_TOLERANCE && parsedTolerance <= MAX_TOLERANCE;

    /**
     * Calorie range accepted by the generator. As in the backend, the side against the goal is limited to 3%.
     */
    const toleranceRange = (() => {
        if (targetCalories === null || !toleranceValid) return null;
        const tolerance = parsedTolerance / 100;
        const opposite = Math.min(tolerance, 0.03);
        const below = dieteticGoal === 'GAIN_WEIGHT' ? opposite : tolerance;
        const above = dieteticGoal === 'LOSE_WEIGHT' ? opposite : tolerance;
        return {
            min: Math.round(targetCalories * (1 - below)),
            max: Math.round(targetCalories * (1 + above)),
            target: targetCalories,
        };
    })();

    /**
     * Counts the meals of each source, so an empty source can be blocked before generating. If the remembered
     * source is empty, all meals are selected.
     */
    useEffect(() => {
        let cancelled = false;
        axiosClient
            .get<Meal[]>('/meals')
            .then((res) => {
                if (cancelled) return;
                const counts = countMealsBySource(res.data, currentUserId);
                setSourceCounts(counts);
                setMealSource((prev) => (counts[prev] === 0 ? 'ALL' : prev));
            })
            .catch(() => {
                if (!cancelled) setSourceCounts(null);
            });
        return () => {
            cancelled = true;
        };
    }, [currentUserId]);

    /** Sets the end date so that the plan covers the given number of days. */
    const applyPreset = (daysCount: number) => {
        setDateTo(addDaysToKey(dateFrom, daysCount - 1));
    };

    /** Selects or unselects a meal type. */
    const toggleMealType = (type: MealType) => {
        setSelectedMealTypes((prev) =>
            prev.includes(type) ? prev.filter((mt) => mt !== type) : [...prev, type]
        );
    };

    /** Validates the options and generates the plan. */
    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');

        if (!dateFrom || !dateTo || dateTo < dateFrom) {
            setError(t('calendar.generate.invalidRange'));
            return;
        }

        if (selectedMealTypes.length === 0) {
            setError(t('calendar.generate.selectMealTypes'));
            return;
        }

        if (sourceCounts && sourceCounts[mealSource] === 0) {
            setError(t('calendar.backend.noMealsForSource'));
            return;
        }

        const parsedServings = parseFloat(servingsPerMeal);
        if (!autoScaleServings && (Number.isNaN(parsedServings) || parsedServings <= 0)) {
            setError(t('calendar.invalidServings'));
            return;
        }

        if (!toleranceValid) {
            setError(t('calendar.generate.toleranceOutOfRange', { min: MIN_TOLERANCE, max: MAX_TOLERANCE }));
            return;
        }
        const safeTolerance = Number.isFinite(parsedTolerance)
            ? Math.min(MAX_TOLERANCE, Math.max(MIN_TOLERANCE, parsedTolerance))
            : 15;

        const orderedMealTypes = ALL_MEAL_TYPES.filter((mt) =>
            selectedMealTypes.includes(mt)
        );

        const payload: MealPlanGenerateRequest = {
            dateFrom,
            dateTo,
            mealTypes: orderedMealTypes,
            mealSource,
            autoScaleServings,
            servingsPerMeal: autoScaleServings ? 1.0 : parsedServings,
            prioritizePantry,
            calorieTolerancePercent: safeTolerance,
            overwriteExisting,
        };

        setGenerating(true);
        savePreferredMealSource(mealSource);
        try {
            const response = await axiosClient.post<GeneratedPlanResponse>(
                '/recommendations/generate-plan',
                payload
            );
            onGenerated(response.data, {
                mealTypes: orderedMealTypes,
                mealSource,
                autoScaleServings,
                servingsPerMeal: autoScaleServings ? 1.0 : parsedServings,
                prioritizePantry,
                calorieTolerancePercent: safeTolerance,
                overwriteExisting,
            });
        } catch (err) {
            const backendMsg = getBackendErrorMessage(err);
            if (backendMsg) {
                setError(translateBackendMessage(backendMsg, t));
            } else {
                setError(t('calendar.generate.error'));
            }
        } finally {
            setGenerating(false);
        }
    };

    return (
        <div
            onClick={onClose}
            className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4"
        >
            <div
                onClick={(e) => e.stopPropagation()}
                className="bg-white rounded-xl shadow-xl w-full max-w-lg max-h-[90vh] flex flex-col overflow-hidden"
            >
                <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
                    <h3 className="text-xl font-bold text-emerald-600">
                        {t('calendar.generate.title')}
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
                    className="px-6 py-5 overflow-y-auto flex flex-col gap-4"
                >
                    {error && (
                        <p className="text-red-600 text-sm bg-red-50 border border-red-200 rounded p-2.5">
                            {error}
                        </p>
                    )}

                    <div className="flex flex-col gap-2">
                        <span className="text-xs font-bold text-gray-600 uppercase tracking-wide">
                            {t('calendar.generate.rangeLabel')}
                        </span>
                        <div className="flex flex-wrap gap-2">
                            <button
                                type="button"
                                onClick={() => applyPreset(1)}
                                className="px-3 py-1 rounded-lg text-xs font-semibold bg-gray-100 hover:bg-emerald-50 hover:text-emerald-700 transition cursor-pointer"
                            >
                                {t('calendar.generate.presetDay')}
                            </button>
                            <button
                                type="button"
                                onClick={() => applyPreset(7)}
                                className="px-3 py-1 rounded-lg text-xs font-semibold bg-gray-100 hover:bg-emerald-50 hover:text-emerald-700 transition cursor-pointer"
                            >
                                {t('calendar.generate.presetWeek')}
                            </button>
                            <button
                                type="button"
                                onClick={() => applyPreset(30)}
                                className="px-3 py-1 rounded-lg text-xs font-semibold bg-gray-100 hover:bg-emerald-50 hover:text-emerald-700 transition cursor-pointer"
                            >
                                {t('calendar.generate.presetMonth')}
                            </button>
                        </div>

                        <div className="grid grid-cols-2 gap-3 mt-1">
                            <label className="block">
                                <span className="block text-xs text-gray-500 mb-1">
                                    {t('calendar.generate.dateFrom')}
                                </span>
                                <input
                                    type="date"
                                    value={dateFrom}
                                    onChange={(e) => {
                                        setDateFrom(e.target.value);
                                        if (e.target.value > dateTo) {
                                            setDateTo(e.target.value);
                                        }
                                    }}
                                    className="w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                    required
                                />
                            </label>
                            <label className="block">
                                <span className="block text-xs text-gray-500 mb-1">
                                    {t('calendar.generate.dateTo')}
                                </span>
                                <input
                                    type="date"
                                    value={dateTo}
                                    min={dateFrom}
                                    onChange={(e) => setDateTo(e.target.value)}
                                    className="w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                    required
                                />
                            </label>
                        </div>
                    </div>

                    <div className="flex flex-col gap-2">
                        <span className="text-xs font-bold text-gray-600 uppercase tracking-wide">
                            {t('calendar.generate.mealSourceLabel')}
                        </span>
                        <div className="grid grid-cols-2 gap-2">
                            {MEAL_SOURCES.map((src) => {
                                const active = mealSource === src;
                                const count = sourceCounts?.[src];
                                const empty = count === 0;
                                return (
                                    <button
                                        key={src}
                                        type="button"
                                        disabled={empty}
                                        onClick={() => setMealSource(src)}
                                        className={`px-3 py-2 rounded-lg border text-xs text-left transition ${
                                            empty
                                                ? 'border-gray-100 bg-gray-50 text-gray-400 cursor-not-allowed'
                                                : active
                                                    ? 'border-emerald-600 bg-emerald-50 text-emerald-800 cursor-pointer'
                                                    : 'border-gray-200 text-gray-600 hover:border-emerald-400 cursor-pointer'
                                        }`}
                                    >
                                        <div className="flex items-center justify-between gap-2 font-semibold">
                                            <span>{t(`calendar.generate.sources.${src}`)}</span>
                                            {count !== undefined && (
                                                <span
                                                    className={`text-[10px] px-1.5 py-0.5 rounded ${
                                                        active
                                                            ? 'bg-emerald-100 text-emerald-800'
                                                            : 'bg-gray-100 text-gray-500'
                                                    }`}
                                                >
                                                    {count}
                                                </span>
                                            )}
                                        </div>
                                        <div className="text-[11px] text-gray-500 mt-0.5 font-normal">
                                            {t(`calendar.generate.sourceHints.${src}`)}
                                        </div>
                                    </button>
                                );
                            })}
                        </div>
                        {sourceCounts && sourceCounts.FAVORITES === 0 && (
                            <p className="text-[11px] text-gray-500">
                                {t('calendar.generate.noFavoritesHint')}
                            </p>
                        )}
                        {sourceCounts && sourceCounts[mealSource] > 0 && sourceCounts[mealSource] < 5 && (
                            <p className="text-[11px] text-amber-700">
                                ⚠ {t('calendar.generate.smallPoolHint', { count: sourceCounts[mealSource] })}
                            </p>
                        )}
                    </div>

                    <div className="flex flex-col gap-2">
                        <span className="text-xs font-bold text-gray-600 uppercase tracking-wide">
                            {t('calendar.generate.mealTypesLabel')}
                        </span>
                        <div className="flex flex-wrap gap-2">
                            {ALL_MEAL_TYPES.map((mt) => {
                                const active = selectedMealTypes.includes(mt);
                                return (
                                    <button
                                        key={mt}
                                        type="button"
                                        onClick={() => toggleMealType(mt)}
                                        className={`px-3 py-1.5 rounded-lg text-xs font-semibold border transition cursor-pointer ${
                                            active
                                                ? 'bg-emerald-50 border-emerald-500 text-emerald-700'
                                                : 'bg-white border-gray-200 text-gray-600 hover:border-emerald-400'
                                        }`}
                                    >
                                        {t(`mealTypes.${mt}`)}
                                    </button>
                                );
                            })}
                        </div>
                    </div>

                    <div className="flex flex-col gap-2">
                        <span className="text-xs font-bold text-gray-600 uppercase tracking-wide">
                            {t('calendar.generate.fillModeLabel')}
                        </span>
                        <div className="grid grid-cols-2 gap-2">
                            <button
                                type="button"
                                onClick={() => setOverwriteExisting(false)}
                                className={`p-2.5 rounded-lg border text-left text-xs transition cursor-pointer ${
                                    !overwriteExisting
                                        ? 'border-emerald-600 bg-emerald-50 text-emerald-800'
                                        : 'border-gray-200 text-gray-600 hover:border-emerald-400'
                                }`}
                            >
                                <div className="font-bold">{t('calendar.generate.fillEmptyOnly')}</div>
                                <div className="text-gray-500 mt-0.5">
                                    {t('calendar.generate.fillEmptyHint')}
                                </div>
                            </button>
                            <button
                                type="button"
                                onClick={() => setOverwriteExisting(true)}
                                className={`p-2.5 rounded-lg border text-left text-xs transition cursor-pointer ${
                                    overwriteExisting
                                        ? 'border-emerald-600 bg-emerald-50 text-emerald-800'
                                        : 'border-gray-200 text-gray-600 hover:border-emerald-400'
                                }`}
                            >
                                <div className="font-bold">{t('calendar.generate.overwriteAll')}</div>
                                <div className="text-gray-500 mt-0.5">
                                    {t('calendar.generate.overwriteHint')}
                                </div>
                            </button>
                        </div>
                    </div>

                    <div className="flex flex-col gap-3 border-t border-gray-100 pt-3">
                        <label className="flex items-start gap-2.5 cursor-pointer">
                            <input
                                type="checkbox"
                                checked={prioritizePantry}
                                onChange={(e) => setPrioritizePantry(e.target.checked)}
                                className="mt-0.5 accent-emerald-600"
                            />
                            <span className="text-sm text-gray-700">
                                <strong className="block text-gray-800">
                                    {t('calendar.generate.zeroWasteLabel')}
                                </strong>
                                <span className="text-xs text-gray-500">
                                    {t('calendar.generate.zeroWasteHint')}
                                </span>
                            </span>
                        </label>

                        <label className="flex items-start gap-2.5 cursor-pointer">
                            <input
                                type="checkbox"
                                checked={autoScaleServings}
                                onChange={(e) => setAutoScaleServings(e.target.checked)}
                                className="mt-0.5 accent-emerald-600"
                            />
                            <span className="text-sm text-gray-700">
                                <strong className="block text-gray-800">
                                    {t('calendar.generate.autoScaleLabel')}
                                </strong>
                                <span className="text-xs text-gray-500">
                                    {t('calendar.generate.autoScaleHint')}
                                </span>
                            </span>
                        </label>

                        <div className="grid grid-cols-2 gap-3">
                            {!autoScaleServings && (
                                <label className="block">
                                    <span className="block text-xs font-semibold text-gray-600 mb-1">
                                        {t('calendar.generate.fixedServings')}
                                    </span>
                                    <input
                                        type="number"
                                        step="any"
                                        min="0.1"
                                        value={servingsPerMeal}
                                        onChange={(e) => setServingsPerMeal(e.target.value)}
                                        className="w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                    />
                                </label>
                            )}

                            <label className="block">
                                <span className="block text-xs font-semibold text-gray-600 mb-1">
                                    {t('calendar.generate.toleranceLabel', { min: MIN_TOLERANCE, max: MAX_TOLERANCE })}
                                </span>
                                <input
                                    type="number"
                                    min={MIN_TOLERANCE}
                                    max={MAX_TOLERANCE}
                                    step={1}
                                    value={calorieTolerancePercent}
                                    onChange={(e) => setCalorieTolerancePercent(e.target.value)}
                                    className="w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                />
                                {!toleranceValid ? (
                                    <span className="block text-xs text-red-600 mt-1">
                                        {t('calendar.generate.toleranceOutOfRange', { min: MIN_TOLERANCE, max: MAX_TOLERANCE })}
                                    </span>
                                ) : toleranceRange && (
                                    <span className="block text-xs text-gray-500 mt-1">
                                        {t(toleranceRangeKey, toleranceRange)}
                                    </span>
                                )}
                            </label>
                        </div>
                    </div>

                    <div className="flex justify-end gap-2 pt-3 border-t border-gray-100">
                        <button
                            type="button"
                            onClick={onClose}
                            className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-200 hover:bg-gray-300 transition cursor-pointer"
                        >
                            {t('common.cancel')}
                        </button>
                        <button
                            type="submit"
                            disabled={generating}
                            className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition disabled:opacity-50 cursor-pointer"
                        >
                            {generating
                                ? t('calendar.generate.generating')
                                : t('calendar.generate.submit')}
                        </button>
                    </div>
                </form>
            </div>
        </div>
    );
}
