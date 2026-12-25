import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import type { ScheduledMealIngredients, ScheduledMealResponse } from '../types/calendar';
import { round1, round2 } from '../utils/amountUnits';
import { approxPieces, entryNutrition, formatGrams, formatHalves } from '../utils/entryIngredients';
import { localizedName } from '../utils/localizedName';

/** Properties of the meal details window. */
interface MealDetailsModalProps {
    /** Planned meal to show. */
    entry: ScheduledMealResponse;
    /** Text under the title, e.g. the day and the meal type. */
    subtitle: string;
    /** Opens the edit dialog; left out for entries that cannot be edited. */
    onEdit?: () => void;
    /** Closes the window. */
    onClose: () => void;
}

/**
 * Shows what a planned meal is made of. It lists every ingredient in grams, and in pieces when their weight is
 * known, for the planned portions. The preparation steps of the meal are shown below.
 */
export default function MealDetailsModal({ entry, subtitle, onEdit, onClose }: MealDetailsModalProps) {
    const { t, i18n } = useTranslation();
    const isEn = i18n.language.startsWith('en');

    /** Ingredients and recipe steps of the meal, or null until they are loaded. */
    const [data, setData] = useState<ScheduledMealIngredients | null>(null);
    const [loadError, setLoadError] = useState(false);

    /** Loads the ingredients of the meal; the result is ignored if the window is closed in the meantime. */
    useEffect(() => {
        let cancelled = false;
        const load = async () => {
            try {
                const res = await axiosClient.get<ScheduledMealIngredients>(`/schedule/${entry.id}/ingredients`);
                if (!cancelled) setData(res.data);
            } catch {
                if (!cancelled) setLoadError(true);
            }
        };
        load();
        return () => {
            cancelled = true;
        };
    }, [entry.id]);

    /** Total weight of the planned portions in grams. */
    const grams = data ? entryNutrition(data.ingredients, entry.servings).grams : 0;
    /** Preparation steps of the meal. */
    const steps = data?.recipeSteps ?? [];

    return (
        <div
            onClick={(e) => {
                e.stopPropagation();
                if (e.target === e.currentTarget) onClose();
            }}
            className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4"
        >
            <div className="bg-white rounded-xl shadow-xl w-full max-w-md max-h-[calc(100vh-2rem)] flex flex-col overflow-hidden">
                <div className="px-5 py-4 border-b border-gray-200 flex items-start justify-between gap-3">
                    <div className="min-w-0">
                        <h3 className="text-lg font-bold text-gray-800 break-words">
                            {localizedName(entry.name, entry.nameEn, isEn)}
                        </h3>
                        <p className="text-xs text-gray-500 mt-0.5">{subtitle}</p>
                    </div>
                    <button
                        type="button"
                        onClick={onClose}
                        aria-label={t('entryIngredients.close')}
                        className="text-gray-400 hover:text-gray-700 text-2xl leading-none px-2 cursor-pointer"
                    >
                        ×
                    </button>
                </div>

                <div className="px-5 py-4 flex flex-col gap-4 overflow-y-auto">
                    <div className="bg-emerald-50 border border-emerald-100 rounded-lg p-3 flex items-center justify-between gap-3">
                        <div className="text-xs text-gray-600">
                            <div className="mb-0.5">
                                {round2(entry.servings)} {t('units.portion')}
                                {grams > 0 && <span> · ≈ {Math.round(grams)} g</span>}
                                {entry.ingredientsChanged && (
                                    <span>
                                        {' '}
                                        · <span className="text-emerald-700">{t('entryIngredients.changed')}</span>
                                    </span>
                                )}
                            </div>
                            <div>
                                {t('macros.proteinShort')} {round1(entry.protein)}g · {t('macros.fatShort')}{' '}
                                {round1(entry.fats)}g · {t('macros.carbsShort')} {round1(entry.carbs)}g
                            </div>
                        </div>
                        <div className="text-lg font-bold text-emerald-700 whitespace-nowrap">
                            {Math.round(entry.calories)} kcal
                        </div>
                    </div>

                    {loadError && <p className="text-sm text-red-600">{t('entryIngredients.loadError')}</p>}
                    {!data && !loadError && <p className="text-sm text-gray-500">{t('common.loading')}</p>}

                    {data && data.ingredients.length > 0 && (
                        <div>
                            <span className="block text-xs font-bold text-gray-600 mb-1.5">
                                {t('entryIngredients.title')}
                            </span>
                            <div className="border border-gray-200 rounded-lg divide-y divide-gray-100">
                                {data.ingredients.map((item) => {
                                    const total = item.gramsPerServing * entry.servings;
                                    const pieces = approxPieces(total, item.pieceWeightG);
                                    return (
                                        <div
                                            key={item.ingredientId}
                                            className="flex items-center justify-between gap-3 px-3 py-2 text-sm"
                                        >
                                            <span className="text-gray-800 min-w-0">
                                                {localizedName(item.name, item.nameEn, isEn)}
                                            </span>
                                            <span className="text-right whitespace-nowrap">
                                                <span className="font-semibold text-gray-800">
                                                    {formatGrams(total)} {t('units.g')}
                                                </span>
                                                {pieces !== null && (
                                                    <span className="text-xs text-gray-500 ml-1.5">
                                                        ≈ {formatHalves(pieces)} {t('ingredients.unitPiece')}
                                                    </span>
                                                )}
                                            </span>
                                        </div>
                                    );
                                })}
                            </div>
                        </div>
                    )}

                    {steps.length > 0 && (
                        <div>
                            <span className="block text-xs font-bold text-gray-600 mb-1.5">
                                {t('entryIngredients.recipe')}
                            </span>
                            <ol className="flex flex-col gap-2">
                                {steps.map((step, index) => (
                                    <li key={index} className="flex items-start gap-2 text-sm text-gray-700">
                                        <span className="w-6 h-6 shrink-0 rounded-full bg-emerald-600 text-white text-xs font-bold flex items-center justify-center">
                                            {index + 1}
                                        </span>
                                        <span className="pt-0.5 break-words min-w-0">{step}</span>
                                    </li>
                                ))}
                            </ol>
                        </div>
                    )}
                </div>

                <div className="px-5 py-3 border-t border-gray-200 bg-gray-50 flex justify-end gap-2">
                    <button
                        type="button"
                        onClick={onClose}
                        className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-200 hover:bg-gray-300 transition cursor-pointer"
                    >
                        {t('entryIngredients.close')}
                    </button>
                    {onEdit && (
                        <button
                            type="button"
                            onClick={onEdit}
                            className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer"
                        >
                            {t('entryIngredients.edit')}
                        </button>
                    )}
                </div>
            </div>
        </div>
    );
}
