import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import axios from 'axios';
import axiosClient from '../api/axiosClient';
import type { MealType } from '../types/diary';
import type {
    GeneratedPlanResponse,
    MealPlanGenerateRequest,
    MealSource,
} from '../types/calendar';

const ALL_MEAL_TYPES: MealType[] = [
    'BREAKFAST',
    'SECOND_BREAKFAST',
    'LUNCH',
    'SNACK',
    'DINNER',
];

const MEAL_SOURCES: MealSource[] = ['ALL', 'OWN', 'FAVORITES', 'OWN_AND_FAVORITES'];

export interface GenerationOptionsSnapshot {
    mealTypes: MealType[];
    mealSource: MealSource;
    autoScaleServings: boolean;
    servingsPerMeal: number;
    prioritizePantry: boolean;
    calorieTolerancePercent: number;
    overwriteExisting: boolean;
}

interface GeneratePlanModalProps {
    initialDate: string;
    defaultMealTypes: MealType[];
    onClose: () => void;
    onGenerated: (plan: GeneratedPlanResponse, options: GenerationOptionsSnapshot) => void;
}

function parseDateKey(dateKey: string): Date {
    const [y, m, d] = dateKey.split('-').map(Number);
    return new Date(y, m - 1, d);
}

function toDateKey(date: Date): string {
    const y = date.getFullYear();
    const m = String(date.getMonth() + 1).padStart(2, '0');
    const d = String(date.getDate()).padStart(2, '0');
    return `${y}-${m}-${d}`;
}

function addDaysToKey(dateKey: string, days: number): string {
    const d = parseDateKey(dateKey);
    d.setDate(d.getDate() + days);
    return toDateKey(d);
}

export default function GeneratePlanModal({
                                              initialDate,
                                              defaultMealTypes,
                                              onClose,
                                              onGenerated,
                                          }: GeneratePlanModalProps) {
    const { t } = useTranslation();

    const [dateFrom, setDateFrom] = useState(initialDate);
    const [dateTo, setDateTo] = useState(addDaysToKey(initialDate, 6));
    const [selectedMealTypes, setSelectedMealTypes] = useState<MealType[]>(
        defaultMealTypes.length > 0 ? defaultMealTypes : ['BREAKFAST', 'LUNCH', 'DINNER']
    );
    const [mealSource, setMealSource] = useState<MealSource>('ALL');
    const [overwriteExisting, setOverwriteExisting] = useState(false);
    const [prioritizePantry, setPrioritizePantry] = useState(true);
    const [autoScaleServings, setAutoScaleServings] = useState(true);
    const [servingsPerMeal, setServingsPerMeal] = useState('1');
    const [calorieTolerancePercent, setCalorieTolerancePercent] = useState('15');

    const [generating, setGenerating] = useState(false);
    const [error, setError] = useState('');

    const applyPreset = (daysCount: number) => {
        setDateTo(addDaysToKey(dateFrom, daysCount - 1));
    };

    const toggleMealType = (type: MealType) => {
        setSelectedMealTypes((prev) =>
            prev.includes(type) ? prev.filter((mt) => mt !== type) : [...prev, type]
        );
    };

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

        const parsedServings = parseFloat(servingsPerMeal);
        if (!autoScaleServings && (Number.isNaN(parsedServings) || parsedServings <= 0)) {
            setError(t('calendar.invalidServings'));
            return;
        }

        const parsedTolerance = parseInt(calorieTolerancePercent, 10);
        const safeTolerance = Number.isFinite(parsedTolerance)
            ? Math.min(50, Math.max(1, parsedTolerance))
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
        };

        setGenerating(true);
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
            if (axios.isAxiosError(err) && err.response?.data?.message) {
                setError(String(err.response.data.message));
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

                    {/* Zakres dat */}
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

                    {/* Źródło posiłków */}
                    <div className="flex flex-col gap-2">
                        <span className="text-xs font-bold text-gray-600 uppercase tracking-wide">
                            {t('calendar.generate.mealSourceLabel')}
                        </span>
                        <div className="grid grid-cols-2 gap-2">
                            {MEAL_SOURCES.map((src) => {
                                const active = mealSource === src;
                                return (
                                    <button
                                        key={src}
                                        type="button"
                                        onClick={() => setMealSource(src)}
                                        className={`px-3 py-2 rounded-lg border text-xs font-semibold text-left transition cursor-pointer ${
                                            active
                                                ? 'border-emerald-600 bg-emerald-50 text-emerald-800'
                                                : 'border-gray-200 text-gray-600 hover:border-emerald-400'
                                        }`}
                                    >
                                        {t(`calendar.generate.sources.${src}`)}
                                    </button>
                                );
                            })}
                        </div>
                    </div>

                    {/* Pory posiłków */}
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

                    {/* Tryb wypełniania */}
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

                    {/* Zero Waste i skalowanie */}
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
                                    {t('calendar.generate.toleranceLabel')} (%)
                                </span>
                                <input
                                    type="number"
                                    min={1}
                                    max={50}
                                    step={1}
                                    value={calorieTolerancePercent}
                                    onChange={(e) => setCalorieTolerancePercent(e.target.value)}
                                    className="w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                />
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