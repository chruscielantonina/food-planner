import { useState, useEffect, useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import type {
    CatalogIngredient,
    CatalogMeal,
    CatalogTag,
    DiaryEntry,
    EntrySourceType,
    MealType,
    UserExclusion,
} from '../types/diary';
import type { Ingredient } from '../types/ingredient';
import type { Meal } from '../types/meal';
import IngredientFormModal from './IngredientFormModal';
import MealFormModal from './MealFormModal';
import { localizedName } from '../utils/localizedName';

interface AddEntryModalProps {
    mealType: MealType;
    mealLabel: string;
    exclusions: UserExclusion[];
    onClose: () => void;
    onAdd: (entry: Omit<DiaryEntry, 'id'>) => void;
}

type ModalIngredient = CatalogIngredient & {
    verified?: boolean;
    brand?: string | null;
    nameEn?: string | null;
};

function round1(value: number): number {
    return Math.round(value * 10) / 10;
}

function normalizeTags(rawTags: unknown): CatalogTag[] {
    if (!Array.isArray(rawTags)) return [];
    return rawTags
        .filter((t): t is { id: string; name: string; nameEn?: string | null } =>
            Boolean(t && t.id && t.name)
        )
        .map((t) => ({ id: String(t.id), name: String(t.name), nameEn: t.nameEn ? String(t.nameEn) : null }));
}

function normalizeMeal(raw: Record<string, unknown>): CatalogMeal {
    const rawIngredients = Array.isArray(raw.ingredients)
        ? (raw.ingredients as Record<string, unknown>[])
        : [];

    const ingredientIds = rawIngredients
        .map((mi) => {
            const nested =
                mi.ingredient && typeof mi.ingredient === 'object'
                    ? (mi.ingredient as Record<string, unknown>)
                    : null;
            return String(nested?.id ?? mi.ingredientId ?? '');
        })
        .filter(Boolean);

    if (raw.leadingIngredientId) {
        const leadingId = String(raw.leadingIngredientId);
        if (!ingredientIds.includes(leadingId)) {
            ingredientIds.push(leadingId);
        }
    }

    const servings = Math.max(1, Number(raw.defaultServings ?? 1) || 1);

    let totalCalories = 0;
    let totalProtein = 0;
    let totalFat = 0;
    let totalCarbs = 0;

    for (const mi of rawIngredients) {
        const nested =
            mi.ingredient && typeof mi.ingredient === 'object'
                ? (mi.ingredient as Record<string, unknown>)
                : null;
        const weightG = Number(mi.weightG ?? 0);
        if (!nested || !Number.isFinite(weightG) || weightG <= 0) continue;

        const factor = weightG / 100;
        totalCalories += Number(nested.calories100g ?? nested.calories ?? 0) * factor;
        totalProtein += Number(nested.protein100g ?? nested.protein ?? 0) * factor;
        totalFat += Number(nested.fats100g ?? nested.fat ?? 0) * factor;
        totalCarbs += Number(nested.carbs100g ?? nested.carbs ?? 0) * factor;
    }

    const hasCalculated = rawIngredients.length > 0;

    return {
        id: String(raw.id),
        name: String(raw.name ?? ''),
        nameEn: raw.nameEn ? String(raw.nameEn) : null,
        calories: hasCalculated
            ? round1(totalCalories / servings)
            : Number(raw.totalCalories ?? raw.calories ?? raw.kcal ?? 0),
        protein: hasCalculated
            ? round1(totalProtein / servings)
            : Number(raw.totalProtein ?? raw.protein ?? 0),
        fat: hasCalculated
            ? round1(totalFat / servings)
            : Number(raw.totalFat ?? raw.fat ?? 0),
        carbs: hasCalculated
            ? round1(totalCarbs / servings)
            : Number(raw.totalCarbs ?? raw.carbs ?? 0),
        tags: normalizeTags(raw.tags),
        ingredientIds,
    };
}

function normalizeIngredient(raw: Record<string, unknown>): ModalIngredient {
    return {
        id: String(raw.id),
        name: String(raw.name ?? ''),
        nameEn: raw.nameEn ? String(raw.nameEn) : null,
        brand: raw.brand ? String(raw.brand) : null,
        calories: Number(raw.calories100g ?? raw.calories ?? raw.caloriesPer100g ?? raw.kcal ?? 0),
        protein: Number(raw.protein100g ?? raw.protein ?? raw.proteinPer100g ?? 0),
        fat: Number(raw.fats100g ?? raw.fat ?? raw.fatPer100g ?? 0),
        carbs: Number(raw.carbs100g ?? raw.carbs ?? raw.carbsPer100g ?? 0),
        tags: normalizeTags(raw.tags),
        verified: Boolean(raw.verified),
    };
}

export default function AddEntryModal({
                                          mealType,
                                          mealLabel,
                                          exclusions,
                                          onClose,
                                          onAdd,
                                      }: AddEntryModalProps) {
    const { t, i18n } = useTranslation();
    const isEn = i18n.language.startsWith('en');

    const [activeTab, setActiveTab] = useState<EntrySourceType>('MEAL');
    const [search, setSearch] = useState('');
    const [meals, setMeals] = useState<CatalogMeal[]>([]);
    const [ingredients, setIngredients] = useState<ModalIngredient[]>([]);
    const [loading, setLoading] = useState(true);
    const [loadError, setLoadError] = useState('');

    const [selectedMeal, setSelectedMeal] = useState<CatalogMeal | null>(null);
    const [selectedIngredient, setSelectedIngredient] = useState<ModalIngredient | null>(null);
    const [quantity, setQuantity] = useState('1');
    const [showNewIngredientModal, setShowNewIngredientModal] = useState(false);
    const [showNewMealModal, setShowNewMealModal] = useState(false);

    useEffect(() => {
        const fetchCatalog = async () => {
            setLoading(true);
            setLoadError('');
            try {
                const [mealsRes, ingredientsRes] = await Promise.allSettled([
                    axiosClient.get<Record<string, unknown>[]>('/meals'),
                    axiosClient.get<Record<string, unknown>[]>('/ingredients'),
                ]);

                if (mealsRes.status === 'fulfilled' && Array.isArray(mealsRes.value.data)) {
                    setMeals(mealsRes.value.data.map(normalizeMeal));
                }
                if (ingredientsRes.status === 'fulfilled' && Array.isArray(ingredientsRes.value.data)) {
                    setIngredients(ingredientsRes.value.data.map(normalizeIngredient));
                }
                if (mealsRes.status === 'rejected' && ingredientsRes.status === 'rejected') {
                    setLoadError(t('addEntry.loadError'));
                }
            } finally {
                setLoading(false);
            }
        };

        fetchCatalog();
    }, []);

    const excludedTagIds = useMemo(
        () => new Set(exclusions.map((e) => e.tagId).filter((id): id is string => Boolean(id))),
        [exclusions]
    );

    const excludedIngredientIds = useMemo(
        () =>
            new Set(
                exclusions.map((e) => e.ingredientId).filter((id): id is string => Boolean(id))
            ),
        [exclusions]
    );

    const getExclusionWarnings = (item: CatalogMeal | ModalIngredient, type: EntrySourceType) => {
        const warnings: string[] = [];

        for (const tag of item.tags) {
            if (excludedTagIds.has(tag.id)) {
                warnings.push(
                    t('addEntry.warningTag', { name: localizedName(tag.name, tag.nameEn, isEn) })
                );
            }
        }

        if (type === 'INGREDIENT' && excludedIngredientIds.has(item.id)) {
            const ing = item as ModalIngredient;
            const displayName = isEn && ing.nameEn ? ing.nameEn : ing.name;
            warnings.push(t('addEntry.warningIngredient', { name: displayName }));
        }

        if (type === 'MEAL') {
            const meal = item as CatalogMeal;
            for (const ingId of meal.ingredientIds) {
                if (excludedIngredientIds.has(ingId)) {
                    const match = exclusions.find((e) => e.ingredientId === ingId);
                    warnings.push(
                        t('addEntry.warningIngredient', {
                            name: match?.ingredientName
                                ? localizedName(match.ingredientName, match.ingredientNameEn, isEn)
                                : ingId,
                        })
                    );
                }
            }
        }

        return warnings;
    };

    const handleTabChange = (tab: EntrySourceType) => {
        setActiveTab(tab);
        setSelectedMeal(null);
        setSelectedIngredient(null);
        setQuantity(tab === 'MEAL' ? '1' : '100');
    };

    const handleSelectMeal = (meal: CatalogMeal) => {
        setSelectedMeal(meal);
        setSelectedIngredient(null);
        setQuantity('1');
    };

    const handleSelectIngredient = (ingredient: ModalIngredient) => {
        setSelectedIngredient(ingredient);
        setSelectedMeal(null);
        setQuantity('100');
    };

    const filteredMeals = meals.filter((m) => {
        const query = search.toLowerCase();
        return (
            m.name.toLowerCase().includes(query) ||
            (m.nameEn?.toLowerCase().includes(query) ?? false)
        );
    });

    const filteredIngredients = ingredients
        .filter((i) => {
            const query = search.toLowerCase();
            return (
                i.name.toLowerCase().includes(query) ||
                (i.nameEn?.toLowerCase().includes(query) ?? false) ||
                (i.brand?.toLowerCase().includes(query) ?? false)
            );
        })
        .sort((a, b) => Number(Boolean(b.verified)) - Number(Boolean(a.verified)));

    const activeItem = activeTab === 'MEAL' ? selectedMeal : selectedIngredient;
    const activeWarnings = activeItem ? getExclusionWarnings(activeItem, activeTab) : [];
    const parsedQty = parseFloat(quantity);
    const baseQty = activeTab === 'MEAL' ? 1 : 100;
    const factor = !Number.isNaN(parsedQty) && parsedQty > 0 ? parsedQty / baseQty : 0;

    const handleConfirm = (e: React.FormEvent) => {
        e.preventDefault();
        if (!activeItem || Number.isNaN(parsedQty) || parsedQty <= 0) return;

        const entryName = localizedName(activeItem.name, activeItem.nameEn, isEn);

        onAdd({
            mealType,
            sourceType: activeTab,
            sourceId: activeItem.id,
            name: entryName,
            quantity: parsedQty,
            unit: activeTab === 'MEAL' ? 'portion' : 'g',
            baseQuantity: baseQty,
            baseCalories: activeItem.calories,
            baseProtein: activeItem.protein,
            baseFat: activeItem.fat,
            baseCarbs: activeItem.carbs,
            calories: Math.round(activeItem.calories * factor),
            protein: Math.round(activeItem.protein * factor * 10) / 10,
            fat: Math.round(activeItem.fat * factor * 10) / 10,
            carbs: Math.round(activeItem.carbs * factor * 10) / 10,
        });
    };

    return (
        <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
            <div className="bg-white rounded-xl shadow-xl w-full max-w-lg max-h-[85vh] flex flex-col overflow-hidden">
                <div className="px-5 py-4 border-b border-gray-200 flex items-center justify-between">
                    <h3 className="text-lg font-bold text-gray-800">
                        {t('addEntry.title', { meal: mealLabel })}
                    </h3>
                    <button
                        type="button"
                        onClick={onClose}
                        aria-label={t('common.cancel')}
                        className="text-gray-400 hover:text-gray-700 text-xl leading-none px-2"
                    >
                        ×
                    </button>
                </div>

                <div className="px-5 pt-4 flex flex-col gap-3">
                    <div className="grid grid-cols-2 gap-2 bg-gray-100 p-1 rounded-lg">
                        <button
                            type="button"
                            onClick={() => handleTabChange('MEAL')}
                            className={`py-2 rounded-md text-sm font-semibold transition ${
                                activeTab === 'MEAL'
                                    ? 'bg-white text-emerald-700 shadow-sm'
                                    : 'text-gray-600 hover:text-gray-800'
                            }`}
                        >
                            {t('addEntry.tabMeals', { number: meals.length })}
                        </button>
                        <button
                            type="button"
                            onClick={() => handleTabChange('INGREDIENT')}
                            className={`py-2 rounded-md text-sm font-semibold transition ${
                                activeTab === 'INGREDIENT'
                                    ? 'bg-white text-emerald-700 shadow-sm'
                                    : 'text-gray-600 hover:text-gray-800'
                            }`}
                        >
                            {t('addEntry.tabIngredients', { number: ingredients.length })}
                        </button>
                    </div>

                    <input
                        type="text"
                        placeholder={
                            activeTab === 'MEAL'
                                ? t('addEntry.searchMeal')
                                : t('addEntry.searchIngredient')
                        }
                        value={search}
                        onChange={(e) => setSearch(e.target.value)}
                        className="w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                    />

                    <button
                        type="button"
                        onClick={() =>
                            activeTab === 'MEAL'
                                ? setShowNewMealModal(true)
                                : setShowNewIngredientModal(true)
                        }
                        className="self-end text-xs font-semibold text-emerald-700 hover:underline"
                    >
                        + {activeTab === 'MEAL' ? t('meals.add') : t('ingredients.add')}
                    </button>
                </div>

                <div className="flex-1 overflow-y-auto px-5 py-3">
                    {loading && (
                        <p className="text-sm text-gray-500 text-center py-6">{t('common.loading')}</p>
                    )}
                    {loadError && <p className="text-sm text-red-500 text-center py-6">{loadError}</p>}

                    {!loading && !loadError && activeTab === 'MEAL' && (
                        <div className="flex flex-col gap-2">
                            {filteredMeals.length === 0 ? (
                                <p className="text-sm text-gray-400 text-center py-6">
                                    {t('addEntry.noMeals')}
                                </p>
                            ) : (
                                filteredMeals.map((meal) => {
                                    const warnings = getExclusionWarnings(meal, 'MEAL');
                                    const isSelected = selectedMeal?.id === meal.id;
                                    return (
                                        <button
                                            key={meal.id}
                                            type="button"
                                            onClick={() => handleSelectMeal(meal)}
                                            className={`w-full text-left p-3 rounded-lg border transition flex items-center justify-between gap-3 ${
                                                isSelected
                                                    ? 'border-emerald-600 bg-emerald-50'
                                                    : 'border-gray-200 hover:border-emerald-400'
                                            }`}
                                        >
                                            <div>
                                                <div className="font-medium text-gray-800 flex items-center gap-2">
                                                    <span>{localizedName(meal.name, meal.nameEn, isEn)}</span>
                                                    {warnings.length > 0 && (
                                                        <span className="text-xs px-2 py-0.5 rounded-full bg-red-100 text-red-700 font-semibold">
                                                            {t('addEntry.exclusionBadge')}
                                                        </span>
                                                    )}
                                                </div>
                                                <div className="text-xs text-gray-500 mt-0.5">
                                                    {t('macros.proteinShort')}: {meal.protein}g ·{' '}
                                                    {t('macros.fatShort')}: {meal.fat}g ·{' '}
                                                    {t('macros.carbsShort')}: {meal.carbs}g
                                                </div>
                                            </div>
                                            <span className="text-sm font-bold text-emerald-700 whitespace-nowrap">
                                                {Math.round(meal.calories)} kcal
                                            </span>
                                        </button>
                                    );
                                })
                            )}
                        </div>
                    )}

                    {!loading && !loadError && activeTab === 'INGREDIENT' && (
                        <div className="flex flex-col gap-2">
                            {filteredIngredients.length === 0 ? (
                                <p className="text-sm text-gray-400 text-center py-6">
                                    {t('addEntry.noIngredients')}
                                </p>
                            ) : (
                                filteredIngredients.map((ingredient) => {
                                    const warnings = getExclusionWarnings(ingredient, 'INGREDIENT');
                                    const isSelected = selectedIngredient?.id === ingredient.id;
                                    return (
                                        <button
                                            key={ingredient.id}
                                            type="button"
                                            onClick={() => handleSelectIngredient(ingredient)}
                                            className={`w-full text-left p-3 rounded-lg border transition flex items-center justify-between gap-3 ${
                                                isSelected
                                                    ? 'border-emerald-600 bg-emerald-50'
                                                    : 'border-gray-200 hover:border-emerald-400'
                                            }`}
                                        >
                                            <div>
                                                <div className="font-medium text-gray-800 flex flex-wrap items-center gap-2">
                                                    <span>
                                                        {isEn && ingredient.nameEn
                                                            ? ingredient.nameEn
                                                            : ingredient.name}
                                                    </span>
                                                    {ingredient.brand && (
                                                        <span className="text-xs font-normal text-gray-500">
                                                            ({ingredient.brand})
                                                        </span>
                                                    )}
                                                    {ingredient.verified && (
                                                        <span className="text-xs px-2 py-0.5 rounded-full bg-emerald-100 text-emerald-800 font-semibold">
                                                            ✓ {t('ingredients.verifiedBadge')}
                                                        </span>
                                                    )}
                                                    {warnings.length > 0 && (
                                                        <span className="text-xs px-2 py-0.5 rounded-full bg-red-100 text-red-700 font-semibold">
                                                            {t('addEntry.exclusionBadge')}
                                                        </span>
                                                    )}
                                                </div>
                                                <div className="text-xs text-gray-500 mt-0.5">
                                                    {t('addEntry.per100g')} · {t('macros.proteinShort')}:{' '}
                                                    {ingredient.protein}g · {t('macros.fatShort')}: {ingredient.fat}g ·{' '}
                                                    {t('macros.carbsShort')}: {ingredient.carbs}g
                                                </div>
                                            </div>
                                            <span className="text-sm font-bold text-emerald-700 whitespace-nowrap">
                                                {Math.round(ingredient.calories)} kcal
                                            </span>
                                        </button>
                                    );
                                })
                            )}
                        </div>
                    )}
                </div>

                {activeItem && (
                    <form
                        onSubmit={handleConfirm}
                        className="px-5 py-4 border-t border-gray-200 bg-gray-50 flex flex-col gap-3"
                    >
                        {activeWarnings.length > 0 && (
                            <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-red-700 text-xs">
                                <span className="font-bold">{t('addEntry.warningPrefix')}</span>{' '}
                                {activeWarnings.join(', ')}.
                            </div>
                        )}

                        <div className="flex items-end gap-3">
                            <label className="flex-1">
                                <span className="block text-xs font-bold text-gray-600 mb-1">
                                    {activeTab === 'MEAL'
                                        ? t('addEntry.servings')
                                        : t('addEntry.amountGrams')}
                                </span>
                                <input
                                    type="number"
                                    step="any"
                                    min="0.01"
                                    value={quantity}
                                    onChange={(e) => setQuantity(e.target.value)}
                                    className="w-full border border-gray-300 bg-white p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                    required
                                />
                            </label>

                            <div className="text-right text-xs text-gray-600 pb-2">
                                <div className="font-bold text-base text-emerald-700">
                                    {Math.round(activeItem.calories * factor)} kcal
                                </div>
                                <div>
                                    {t('macros.proteinShort')} {Math.round(activeItem.protein * factor)}g ·{' '}
                                    {t('macros.fatShort')} {Math.round(activeItem.fat * factor)}g ·{' '}
                                    {t('macros.carbsShort')} {Math.round(activeItem.carbs * factor)}g
                                </div>
                            </div>
                        </div>

                        <div className="flex justify-end gap-2">
                            <button
                                type="button"
                                onClick={onClose}
                                className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-200 hover:bg-gray-300 transition"
                            >
                                {t('common.cancel')}
                            </button>
                            <button
                                type="submit"
                                className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition"
                            >
                                {t('addEntry.submit')}
                            </button>
                        </div>
                    </form>
                )}
            </div>

            {showNewIngredientModal && (
                <IngredientFormModal
                    onClose={() => setShowNewIngredientModal(false)}
                    onSaved={(created: Ingredient) => {
                        const mapped = normalizeIngredient(
                            created as unknown as Record<string, unknown>
                        );
                        setIngredients((prev) => [mapped, ...prev]);
                        setShowNewIngredientModal(false);
                        handleSelectIngredient(mapped);
                    }}
                />
            )}

            {showNewMealModal && (
                <MealFormModal
                    onClose={() => setShowNewMealModal(false)}
                    onSaved={(created: Meal) => {
                        // Put the new meal at the top of the list and select it right away
                        const mapped = normalizeMeal(created as unknown as Record<string, unknown>);
                        setMeals((prev) => [mapped, ...prev.filter((m) => m.id !== mapped.id)]);
                        setShowNewMealModal(false);
                        setSearch('');
                        handleSelectMeal(mapped);
                    }}
                />
            )}
        </div>
    );
}