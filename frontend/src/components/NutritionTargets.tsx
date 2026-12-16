import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import axios from 'axios';
import axiosClient from '../api/axiosClient';
import { getBackendErrorMessage } from '../api/errors';

type MacroMode = 'AUTO' | 'PERCENT' | 'GRAMS';

interface NutritionTargetsResponse {
    targetCalories: number;
    targetProteinG: number;
    targetFatsG: number;
    targetCarbsG: number;
    targetVitaminAMcg: number;
    targetVitaminCMg: number;
    targetVitaminDMcg: number;
    targetVitaminEMg: number;
    targetVitaminB12Mcg: number;
    updatedAt?: string;
    calculatedCalories?: number;
    customCalories?: number | null;
    macroMode?: MacroMode | null;
    proteinPercent?: number | null;
    fatsPercent?: number | null;
    carbsPercent?: number | null;
}

interface MacroValues {
    protein: string;
    fats: string;
    carbs: string;
}

const KCAL_PER_GRAM = { protein: 4, fats: 9, carbs: 4 } as const;
const MACRO_KEYS = ['protein', 'fats', 'carbs'] as const;
type MacroKey = (typeof MACRO_KEYS)[number];

const MIN_CALORIES = 800;
const MAX_CALORIES = 6000;
const MAX_GRAMS = 1000;

const INPUT_CLASS =
    'w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500';

const parseNumber = (value: string): number | null => {
    if (value.trim() === '') return null;
    const parsed = Number(value.replace(',', '.'));
    return Number.isFinite(parsed) ? parsed : null;
};

interface SegmentedOption<T extends string> {
    value: T;
    label: string;
}

interface SegmentedControlProps<T extends string> {
    value: T;
    options: SegmentedOption<T>[];
    onChange: (value: T) => void;
}

function SegmentedControl<T extends string>({ value, options, onChange }: SegmentedControlProps<T>) {
    return (
        <div className="inline-flex flex-wrap gap-1 bg-gray-100 p-1 rounded-xl w-fit">
            {options.map((option) => {
                const active = option.value === value;
                return (
                    <button
                        key={option.value}
                        type="button"
                        onClick={() => onChange(option.value)}
                        className={`px-3.5 py-1.5 rounded-lg text-sm font-semibold transition cursor-pointer ${
                            active ? 'bg-white text-emerald-700 shadow-sm' : 'text-gray-500 hover:text-gray-800'
                        }`}
                    >
                        {option.label}
                    </button>
                );
            })}
        </div>
    );
}

export default function NutritionTargets() {
    const { t, i18n } = useTranslation();
    const locale = i18n.language.startsWith('pl') ? 'pl-PL' : 'en-US';

    const [targets, setTargets] = useState<NutritionTargetsResponse | null>(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');

    const [editing, setEditing] = useState(false);
    const [saving, setSaving] = useState(false);
    const [formError, setFormError] = useState('');
    const [useCustomCalories, setUseCustomCalories] = useState(false);
    const [caloriesInput, setCaloriesInput] = useState('');
    const [macroMode, setMacroMode] = useState<MacroMode>('AUTO');
    const [percentInputs, setPercentInputs] = useState<MacroValues>({ protein: '', fats: '', carbs: '' });
    const [gramInputs, setGramInputs] = useState<MacroValues>({ protein: '', fats: '', carbs: '' });

    useEffect(() => {
        const fetchTargets = async () => {
            try {
                const response = await axiosClient.get<NutritionTargetsResponse>('/profile/me');
                setTargets(response.data);
            } catch (err) {
                if (axios.isAxiosError(err) && err.response && err.response.status !== 404) {
                    setError(t('targets.loadError'));
                }
            } finally {
                setLoading(false);
            }
        };

        fetchTargets();
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, []);

    const formatUpdatedAt = (isoString?: string) => {
        if (!isoString) return null;
        const date = new Date(isoString);
        if (Number.isNaN(date.getTime())) return null;
        return new Intl.DateTimeFormat(locale, {
            day: 'numeric',
            month: 'long',
            year: 'numeric',
        }).format(date);
    };

    const calcMacroPercent = (grams: number, kcalPerGram: number, totalCalories: number) => {
        if (!totalCalories || totalCalories <= 0) return 0;
        return Math.round(((grams * kcalPerGram) / totalCalories) * 100);
    };

    const updatedAtLabel = formatUpdatedAt(targets?.updatedAt);
    const currentMacroMode: MacroMode = targets?.macroMode ?? 'AUTO';
    const hasCustomCalories = targets?.customCalories != null;
    const hasCustomTargets = hasCustomCalories || currentMacroMode !== 'AUTO';
    const calculatedCalories = targets?.calculatedCalories || targets?.targetCalories || 0;

    // Opens the editor pre-filled with the currently effective targets
    const openEditor = () => {
        if (!targets) return;
        const kcal = targets.targetCalories;
        setUseCustomCalories(hasCustomCalories);
        setCaloriesInput(String(targets.customCalories ?? kcal));
        setMacroMode(currentMacroMode);
        setPercentInputs({
            protein: String(targets.proteinPercent ?? calcMacroPercent(targets.targetProteinG, 4, kcal)),
            fats: String(targets.fatsPercent ?? calcMacroPercent(targets.targetFatsG, 9, kcal)),
            carbs: String(targets.carbsPercent ?? calcMacroPercent(targets.targetCarbsG, 4, kcal)),
        });
        setGramInputs({
            protein: String(Math.round(targets.targetProteinG)),
            fats: String(Math.round(targets.targetFatsG)),
            carbs: String(Math.round(targets.targetCarbsG)),
        });
        setFormError('');
        setEditing(true);
    };

    // Calorie target used for live previews inside the editor
    const previewCalories = (() => {
        if (!useCustomCalories) return calculatedCalories;
        const parsed = parseNumber(caloriesInput);
        return parsed && parsed > 0 ? Math.round(parsed) : 0;
    })();

    const percentValues = MACRO_KEYS.map((key) => parseNumber(percentInputs[key]));
    const percentSum = percentValues.reduce<number>((sum, value) => sum + (value ?? 0), 0);

    const gramValues = MACRO_KEYS.map((key) => parseNumber(gramInputs[key]));
    const gramsKcal = Math.round(
        MACRO_KEYS.reduce((sum, key, i) => sum + (gramValues[i] ?? 0) * KCAL_PER_GRAM[key], 0)
    );
    const gramsKcalMismatch =
        previewCalories > 0 && Math.abs(gramsKcal - previewCalories) / previewCalories > 0.05;

    const gramsFromPercent = (key: MacroKey, percent: number | null) => {
        if (percent == null || previewCalories <= 0) return 0;
        return Math.round((previewCalories * percent) / 100 / KCAL_PER_GRAM[key]);
    };

    const validate = (): string | null => {
        if (useCustomCalories) {
            const kcal = parseNumber(caloriesInput);
            if (kcal == null || kcal < MIN_CALORIES || kcal > MAX_CALORIES) {
                return t('targets.caloriesError', { min: MIN_CALORIES, max: MAX_CALORIES });
            }
        }
        if (macroMode === 'PERCENT') {
            const invalid = percentValues.some(
                (value) => value == null || value < 0 || value > 100 || !Number.isInteger(value)
            );
            if (invalid) return t('targets.percentError');
            if (percentSum !== 100) return t('targets.percentSumError');
        }
        if (macroMode === 'GRAMS') {
            const invalid = gramValues.some((value) => value == null || value < 0 || value > MAX_GRAMS);
            if (invalid) return t('targets.gramsError', { max: MAX_GRAMS });
        }
        return null;
    };

    const handleSave = async () => {
        const validationError = validate();
        if (validationError) {
            setFormError(validationError);
            return;
        }

        const payload = {
            customCalories: useCustomCalories ? Math.round(parseNumber(caloriesInput) ?? 0) : null,
            macroMode,
            proteinPercent: macroMode === 'PERCENT' ? percentValues[0] : null,
            fatsPercent: macroMode === 'PERCENT' ? percentValues[1] : null,
            carbsPercent: macroMode === 'PERCENT' ? percentValues[2] : null,
            proteinG: macroMode === 'GRAMS' ? gramValues[0] : null,
            fatsG: macroMode === 'GRAMS' ? gramValues[1] : null,
            carbsG: macroMode === 'GRAMS' ? gramValues[2] : null,
        };

        setSaving(true);
        setFormError('');
        try {
            const response = await axiosClient.put<NutritionTargetsResponse>('/profile/targets', payload);
            setTargets(response.data);
            setEditing(false);
        } catch (err) {
            setFormError(getBackendErrorMessage(err) ?? t('targets.saveError'));
        } finally {
            setSaving(false);
        }
    };

    const handleReset = async () => {
        setSaving(true);
        setError('');
        try {
            const response = await axiosClient.delete<NutritionTargetsResponse>('/profile/targets');
            setTargets(response.data);
            setEditing(false);
        } catch (err) {
            setError(getBackendErrorMessage(err) ?? t('targets.resetError'));
        } finally {
            setSaving(false);
        }
    };

    const vitamins = targets
        ? [
            { name: 'A', value: `${targets.targetVitaminAMcg} µg` },
            { name: 'C', value: `${targets.targetVitaminCMg} mg` },
            { name: 'D', value: `${targets.targetVitaminDMcg} µg` },
            { name: 'E', value: `${targets.targetVitaminEMg} mg` },
            { name: 'B12', value: `${targets.targetVitaminB12Mcg} µg` },
        ]
        : [];

    const macroLabels: Record<MacroKey, string> = {
        protein: t('targets.protein'),
        fats: t('targets.fat'),
        carbs: t('targets.carbohydrates'),
    };

    return (
        <div className="max-w-2xl mx-auto mt-10 pb-12 flex flex-col gap-5">
            <Link
                to="/profile/diet"
                className="inline-flex items-center gap-1.5 text-sm font-medium text-emerald-700 hover:text-emerald-900 w-fit"
            >
                {t('targets.backToDiet')}
            </Link>

            <div className="flex flex-wrap items-baseline justify-between gap-2">
                <h1 className="text-3xl font-bold text-gray-800">{t('targets.title')}</h1>
                {updatedAtLabel && (
                    <span className="text-xs text-gray-400">
                        {t('targets.updated', { date: updatedAtLabel })}
                    </span>
                )}
            </div>

            {loading && (
                <div className="bg-white border border-gray-200 rounded-2xl p-6 text-sm text-gray-500">
                    {t('targets.loading')}
                </div>
            )}

            {error && (
                <div className="bg-red-50 border border-red-200 text-red-700 text-sm font-medium px-4 py-3 rounded-xl">
                    {error}
                </div>
            )}

            {!loading && !error && !targets && (
                <div className="bg-white border border-gray-200 rounded-2xl p-6 shadow-sm flex flex-col items-start gap-3">
                    <h2 className="text-lg font-semibold text-gray-800">{t('targets.emptyTitle')}</h2>
                    <p className="text-sm text-gray-500">{t('targets.emptyHint')}</p>
                    <Link
                        to="/profile/diet"
                        className="mt-1 bg-emerald-600 text-white text-sm font-bold px-4 py-2.5 rounded-xl hover:bg-emerald-700 transition"
                    >
                        {t('targets.goToProfile')}
                    </Link>
                </div>
            )}

            {!loading && targets && (
                <>
                    <div className="bg-emerald-50 border border-emerald-200 rounded-2xl p-6 flex flex-col gap-5">
                        <div className="flex items-start justify-between flex-wrap gap-2">
                            <div className="flex flex-col gap-1.5">
                                <span className="text-sm font-bold text-emerald-800 uppercase tracking-wide">
                                    {t('targets.dailyRequirement')}
                                </span>
                                <span
                                    className={`w-fit text-xs font-semibold px-2 py-0.5 rounded-full ${
                                        hasCustomTargets
                                            ? 'bg-amber-100 text-amber-800'
                                            : 'bg-white text-emerald-700 border border-emerald-200'
                                    }`}
                                >
                                    {hasCustomTargets ? t('targets.customBadge') : t('targets.calculatedBadge')}
                                </span>
                            </div>
                            <div className="text-right">
                                <div>
                                    <span className="text-4xl font-extrabold text-emerald-700">
                                        {targets.targetCalories}
                                    </span>
                                    <span className="text-base font-semibold text-emerald-800 ml-1.5">kcal</span>
                                </div>
                                {hasCustomCalories && (
                                    <span className="block text-xs text-gray-500 mt-1">
                                        {t('targets.calculatedValue', { kcal: calculatedCalories })}
                                    </span>
                                )}
                            </div>
                        </div>

                        <div className="grid grid-cols-1 sm:grid-cols-3 gap-2 sm:gap-3 sm:text-center">
                            <div className="bg-white rounded-xl px-4 py-2.5 sm:p-4 border border-emerald-100 flex items-baseline gap-3 sm:block">
                                <span className="block flex-1 text-xs text-gray-500 font-semibold">
                                    {t('targets.protein')}
                                </span>
                                <span className="block text-xl font-bold text-gray-800 whitespace-nowrap sm:mt-1">
                                    {Math.round(targets.targetProteinG)} g
                                </span>
                                <span className="block w-24 sm:w-auto text-right sm:text-center text-xs text-protein-700 font-medium sm:mt-0.5">
                                    {t('targets.energyPercent', {
                                        percent: calcMacroPercent(targets.targetProteinG, 4, targets.targetCalories),
                                    })}
                                </span>
                            </div>

                            <div className="bg-white rounded-xl px-4 py-2.5 sm:p-4 border border-emerald-100 flex items-baseline gap-3 sm:block">
                                <span className="block flex-1 text-xs text-gray-500 font-semibold">
                                    {t('targets.fat')}
                                </span>
                                <span className="block text-xl font-bold text-gray-800 whitespace-nowrap sm:mt-1">
                                    {Math.round(targets.targetFatsG)} g
                                </span>
                                <span className="block w-24 sm:w-auto text-right sm:text-center text-xs text-fat-700 font-medium sm:mt-0.5">
                                    {t('targets.energyPercent', {
                                        percent: calcMacroPercent(targets.targetFatsG, 9, targets.targetCalories),
                                    })}
                                </span>
                            </div>

                            <div className="bg-white rounded-xl px-4 py-2.5 sm:p-4 border border-emerald-100 flex items-baseline gap-3 sm:block">
                                <span className="block flex-1 text-xs text-gray-500 font-semibold">
                                    {t('targets.carbohydrates')}
                                </span>
                                <span className="block text-xl font-bold text-gray-800 whitespace-nowrap sm:mt-1">
                                    {Math.round(targets.targetCarbsG)} g
                                </span>
                                <span className="block w-24 sm:w-auto text-right sm:text-center text-xs text-carbs-700 font-medium sm:mt-0.5">
                                    {t('targets.energyPercent', {
                                        percent: calcMacroPercent(targets.targetCarbsG, 4, targets.targetCalories),
                                    })}
                                </span>
                            </div>
                        </div>

                        {!editing && (
                            <div className="flex flex-wrap items-center justify-end gap-2">
                                {hasCustomTargets && (
                                    <button
                                        type="button"
                                        onClick={handleReset}
                                        disabled={saving}
                                        className="px-4 py-2 rounded-lg text-sm font-semibold text-gray-600 bg-white border border-gray-200 hover:bg-gray-50 transition cursor-pointer disabled:opacity-50"
                                    >
                                        {t('targets.resetToCalculated')}
                                    </button>
                                )}
                                <button
                                    type="button"
                                    onClick={openEditor}
                                    className="px-4 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer"
                                >
                                    {hasCustomTargets ? t('targets.editCustom') : t('targets.setCustom')}
                                </button>
                            </div>
                        )}
                    </div>

                    {editing && (
                        <div className="bg-white border border-gray-200 rounded-2xl p-6 shadow-sm flex flex-col gap-6">
                            <div>
                                <h2 className="text-lg font-semibold text-gray-800">{t('targets.editorTitle')}</h2>
                                <p className="text-sm text-gray-500 mt-1">{t('targets.editorHint')}</p>
                            </div>

                            <div className="flex flex-col gap-3">
                                <span className="text-sm font-bold text-gray-700">{t('targets.caloriesLabel')}</span>
                                <SegmentedControl<'calc' | 'custom'>
                                    value={useCustomCalories ? 'custom' : 'calc'}
                                    onChange={(value) => setUseCustomCalories(value === 'custom')}
                                    options={[
                                        { value: 'calc', label: t('targets.caloriesAuto', { kcal: calculatedCalories }) },
                                        { value: 'custom', label: t('targets.caloriesCustom') },
                                    ]}
                                />
                                {useCustomCalories && (
                                    <label className="flex items-center gap-2 max-w-xs">
                                        <input
                                            type="number"
                                            min={MIN_CALORIES}
                                            max={MAX_CALORIES}
                                            step={10}
                                            value={caloriesInput}
                                            onChange={(e) => setCaloriesInput(e.target.value)}
                                            className={INPUT_CLASS}
                                        />
                                        <span className="text-sm font-semibold text-gray-600">kcal</span>
                                    </label>
                                )}
                            </div>

                            <div className="flex flex-col gap-3">
                                <span className="text-sm font-bold text-gray-700">{t('targets.macrosLabel')}</span>
                                <SegmentedControl<MacroMode>
                                    value={macroMode}
                                    onChange={setMacroMode}
                                    options={[
                                        { value: 'AUTO', label: t('targets.macroModeAuto') },
                                        { value: 'PERCENT', label: t('targets.macroModePercent') },
                                        { value: 'GRAMS', label: t('targets.macroModeGrams') },
                                    ]}
                                />

                                {macroMode === 'AUTO' && (
                                    <p className="text-sm text-gray-500">{t('targets.macroAutoHint')}</p>
                                )}

                                {macroMode === 'PERCENT' && (
                                    <>
                                        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                                            {MACRO_KEYS.map((key, i) => (
                                                <label key={key} className="flex flex-col gap-1">
                                                    <span className="text-xs font-semibold text-gray-500">
                                                        {macroLabels[key]}
                                                    </span>
                                                    <div className="flex items-center gap-2">
                                                        <input
                                                            type="number"
                                                            min={0}
                                                            max={100}
                                                            step={1}
                                                            value={percentInputs[key]}
                                                            onChange={(e) =>
                                                                setPercentInputs((prev) => ({ ...prev, [key]: e.target.value }))
                                                            }
                                                            className={INPUT_CLASS}
                                                        />
                                                        <span className="text-sm font-semibold text-gray-600">%</span>
                                                    </div>
                                                    <span className="text-xs text-gray-400">
                                                        {t('targets.gramsEquals', {
                                                            grams: gramsFromPercent(key, percentValues[i]),
                                                        })}
                                                    </span>
                                                </label>
                                            ))}
                                        </div>
                                        <span
                                            className={`text-sm font-semibold ${
                                                percentSum === 100 ? 'text-emerald-700' : 'text-red-600'
                                            }`}
                                        >
                                            {t('targets.percentSum', { sum: percentSum })}
                                        </span>
                                    </>
                                )}

                                {macroMode === 'GRAMS' && (
                                    <>
                                        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                                            {MACRO_KEYS.map((key, i) => (
                                                <label key={key} className="flex flex-col gap-1">
                                                    <span className="text-xs font-semibold text-gray-500">
                                                        {macroLabels[key]}
                                                    </span>
                                                    <div className="flex items-center gap-2">
                                                        <input
                                                            type="number"
                                                            min={0}
                                                            max={MAX_GRAMS}
                                                            step={1}
                                                            value={gramInputs[key]}
                                                            onChange={(e) =>
                                                                setGramInputs((prev) => ({ ...prev, [key]: e.target.value }))
                                                            }
                                                            className={INPUT_CLASS}
                                                        />
                                                        <span className="text-sm font-semibold text-gray-600">g</span>
                                                    </div>
                                                    <span className="text-xs text-gray-400">
                                                        {t('targets.percentEquals', {
                                                            percent: calcMacroPercent(
                                                                gramValues[i] ?? 0,
                                                                KCAL_PER_GRAM[key],
                                                                previewCalories
                                                            ),
                                                        })}
                                                    </span>
                                                </label>
                                            ))}
                                        </div>
                                        <p className={`text-sm ${gramsKcalMismatch ? 'text-amber-700' : 'text-gray-500'}`}>
                                            {t('targets.gramsKcal', { kcal: gramsKcal })}
                                            {gramsKcalMismatch &&
                                                ` ${t('targets.gramsKcalMismatch', { target: previewCalories })}`}
                                        </p>
                                    </>
                                )}
                            </div>

                            {formError && (
                                <div className="bg-red-50 border border-red-200 text-red-700 text-sm font-medium px-4 py-3 rounded-xl">
                                    {formError}
                                </div>
                            )}

                            <div className="flex flex-wrap justify-end gap-2">
                                <button
                                    type="button"
                                    onClick={() => setEditing(false)}
                                    disabled={saving}
                                    className="px-5 py-2 rounded-lg text-sm font-semibold text-gray-600 hover:bg-gray-100 transition cursor-pointer disabled:opacity-50"
                                >
                                    {t('common.cancel')}
                                </button>
                                <button
                                    type="button"
                                    onClick={handleSave}
                                    disabled={saving}
                                    className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer disabled:opacity-50"
                                >
                                    {saving ? t('targets.saving') : t('common.save')}
                                </button>
                            </div>
                        </div>
                    )}

                    <div className="flex flex-col gap-2">
                        <h2 className="text-sm font-bold text-gray-500 uppercase tracking-wide px-1">
                            {t('targets.vitaminsTitle')}
                        </h2>

                        <div className="flex flex-col gap-1.5">
                            {vitamins.map((vit, index) => {
                                const isFirst = index === 0;
                                const isLast = index === vitamins.length - 1;
                                const roundingClass = isFirst
                                    ? 'rounded-t-2xl rounded-b-md'
                                    : isLast
                                        ? 'rounded-t-md rounded-b-2xl'
                                        : 'rounded-md';

                                return (
                                    <div
                                        key={vit.name}
                                        className={`bg-white border border-gray-200 ${roundingClass} px-5 py-3.5 flex items-center justify-between`}
                                    >
                                        <span className="text-sm font-semibold text-gray-800">
                                            {t('targets.vitamin', { name: vit.name })}
                                        </span>
                                        <span className="text-sm font-bold text-emerald-700">{vit.value}</span>
                                    </div>
                                );
                            })}
                        </div>
                    </div>

                    <div className="pt-1 flex justify-end">
                        <Link
                            to="/profile/diet"
                            className="text-sm font-semibold text-emerald-700 hover:text-emerald-900 transition"
                        >
                            {t('targets.editProfile')}
                        </Link>
                    </div>
                </>
            )}
        </div>
    );
}
