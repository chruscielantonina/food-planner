import { useState, useEffect, useMemo, useCallback } from 'react';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import { getBackendErrorMessage } from '../api/errors';
import type { MealType, UserExclusion } from '../types/diary';
import type { Ingredient } from '../types/ingredient';
import type { Meal } from '../types/meal';
import type {
    GeneratedMealSlotResponse,
    MealPrepBatchResponse,
    EntryIngredient,
    MealSource,
    ScheduledMealIngredients,
    ScheduledMealResponse,
    SingleMealRecommendationResponse,
} from '../types/calendar';
import {
    MEAL_SOURCES,
    loadPreferredMealSource,
    savePreferredMealSource,
    translateBackendMessage,
    translatePlanWarning,
} from '../utils/mealSource';
import { localizedName } from '../utils/localizedName';
import {
    draftIngredientsData,
    entryIngredientsPayload,
    entryNutrition,
    sameIngredients,
    type EntryIngredientsPayload,
} from '../utils/entryIngredients';
import MealFormModal from './MealFormModal';
import IngredientFormModal from './IngredientFormModal';
import AmountPickerModal from './AmountPickerModal';
import MealEntryModal, { type MealEntrySelection } from './MealEntryModal';
import OptionalTimeField from './OptionalTimeField';
import {
    bestUnitFor,
    defaultIngredientSelection,
    ingredientUnitOptions,
    mealPortionWeightG,
    mealUnitOptions,
    round2,
    unitLabelKey,
    type AmountSelection,
    type AmountUnitOption,
} from '../utils/amountUnits';
import { DiceIcon } from './Icons';
import { matchesIngredientQuery } from '../utils/ingredientSearch';

/** Tab of the window: recommendations, manual choice, cooked batch or editing. */
export type SlotModalMode = 'recommend' | 'manual' | 'batch' | 'edit';

/** Properties of the calendar slot window. */
interface ScheduleSlotModalProps {
    /** Date of the slot in the `YYYY-MM-DD` format. */
    date: string;
    /** Meal type of the slot. */
    mealType: MealType;
    /** Tab shown when the window opens. */
    initialTab: SlotModalMode;
    /** Saved entry to edit, used with the `edit` tab. */
    editingScheduled?: ScheduledMealResponse | null;
    /** Id of the saved entry to replace; a new one is added when not given. */
    replaceScheduledMealId?: string | null;
    /** Time of the replaced entry, kept unless the user changes it. */
    replaceScheduledTime?: string | null;
    /** Meal from the plan preview to replace. */
    draftSlot?: GeneratedMealSlotResponse | null;
    /** Cooked batches that still have portions to assign. */
    activeBatches: MealPrepBatchResponse[];
    /** Closes the window without changes. */
    onClose: () => void;
    /** Called after the schedule is changed, so the calendar can refresh. */
    onScheduleChanged: () => void;
    /** Called with the meal that replaces the one from the plan preview. */
    onDraftSlotSelected?: (slot: GeneratedMealSlotResponse) => void;
}

/** All meal types in the order of the day. */
const ALL_MEAL_TYPES: MealType[] = [
    'BREAKFAST',
    'SECOND_BREAKFAST',
    'LUNCH',
    'SNACK',
    'DINNER',
];


/**
 * Rounds a number to one decimal place.
 *
 * @param val - the number to round
 * @returns the rounded number
 */
function round1(val: number): number {
    return Math.round(val * 10) / 10;
}

/**
 * Finds the units in which the amount of a meal can be given.
 *
 * @param meal - the meal with its ingredients
 * @returns the available units
 */
function mealOptions(meal: Meal): AmountUnitOption[] {
    return mealUnitOptions(
        mealPortionWeightG(
            (meal.ingredients ?? []).map((mi) => mi.weightG),
            meal.defaultServings
        )
    );
}

/**
 * Converts the chosen amount to the stored value: portions for meals, grams for ingredients.
 *
 * @param selection - the amount chosen by the user
 * @param isMeal - true for a meal, false for an ingredient
 * @returns the rounded amount
 */
function toServings(selection: AmountSelection, isMeal: boolean): number {
    return isMeal ? round2(selection.baseQty) : round1(selection.baseQty);
}

/**
 * Calculates the nutrition values of one portion of a meal.
 *
 * @param meal - the meal with its ingredients
 * @returns the rounded calories and macronutrients
 */
function calcMealPerServing(meal: Meal) {
    const servings = Math.max(1, meal.defaultServings || 1);
    let calories = 0;
    let protein = 0;
    let fats = 0;
    let carbs = 0;
    for (const mi of meal.ingredients ?? []) {
        const f = (mi.weightG || 0) / 100;
        calories += (mi.ingredient.calories100g ?? 0) * f;
        protein += (mi.ingredient.protein100g ?? 0) * f;
        fats += (mi.ingredient.fats100g ?? 0) * f;
        carbs += (mi.ingredient.carbs100g ?? 0) * f;
    }
    return {
        calories: round1(calories / servings),
        protein: round1(protein / servings),
        fats: round1(fats / servings),
        carbs: round1(carbs / servings),
    };
}

/**
 * Window for filling one slot of the calendar. A meal can be chosen from recommendations, picked by hand from
 * the database or taken from a cooked batch, and an existing entry can be edited or replaced. The same window
 * replaces a meal in the generated plan preview, without saving anything to the schedule.
 */
export default function ScheduleSlotModal({
                                              date,
                                              mealType,
                                              initialTab,
                                              editingScheduled,
                                              replaceScheduledMealId,
                                              replaceScheduledTime,
                                              draftSlot,
                                              activeBatches,
                                              onClose,
                                              onScheduleChanged,
                                              onDraftSlotSelected,
                                          }: ScheduleSlotModalProps) {
    const { t, i18n } = useTranslation();
    const isEn = i18n.language.startsWith('en');
    /** True when a meal from the plan preview is being replaced. */
    const isDraftMode = Boolean(draftSlot && onDraftSlotSelected);
    /** True when a saved entry is being edited. */
    const isEditMode = initialTab === 'edit' && Boolean(editingScheduled);
    /** Date shown in the header, with the day of the week. */
    const formattedDate = new Intl.DateTimeFormat(i18n.language, {
        weekday: 'long',
        day: 'numeric',
        month: 'long',
    }).format(new Date(`${date}T00:00:00`));

    const [activeTab, setActiveTab] = useState<SlotModalMode>(initialTab);
    const [error, setError] = useState('');
    const [saving, setSaving] = useState(false);
    /** Optional time, shared by all ways of adding a meal. */
    const [slotTime, setSlotTime] = useState(
        replaceScheduledTime ? replaceScheduledTime.slice(0, 5) : ''
    );
    /** Time sent when an entry is replaced; an empty field removes it. */
    const replaceTimeFields = {
        scheduledTime: slotTime || null,
        clearScheduledTime: !slotTime,
    };

    const [recLoading, setRecLoading] = useState(false);
    /** Recommendations returned by the backend. */
    const [recData, setRecData] = useState<SingleMealRecommendationResponse | null>(null);
    const [prioritizePantry, setPrioritizePantry] = useState(true);
    const [autoScale, setAutoScale] = useState(true);
    const [mealSource, setMealSource] = useState<MealSource>(loadPreferredMealSource);
    /** Ids of the meals already shown, left out of the next recommendations. */
    const [excludedIds, setExcludedIds] = useState<string[]>(() =>
        draftSlot ? [draftSlot.mealId] : []
    );

    /** Type of items shown in the manual choice: meals or ingredients. */
    const [manualSource, setManualSource] = useState<'MEAL' | 'INGREDIENT'>('MEAL');
    const [meals, setMeals] = useState<Meal[]>([]);
    const [ingredients, setIngredients] = useState<Ingredient[]>([]);
    const [catalogLoading, setCatalogLoading] = useState(false);
    const [search, setSearch] = useState('');
    /** Meal picked from the list, waiting for its amount. */
    const [selectedMeal, setSelectedMeal] = useState<Meal | null>(null);
    /** Ingredient picked from the list, waiting for its amount. */
    const [selectedIngredient, setSelectedIngredient] = useState<Ingredient | null>(null);
    /** Tags and ingredients excluded by the user. */
    const [exclusions, setExclusions] = useState<UserExclusion[]>([]);
    const [showNewMealModal, setShowNewMealModal] = useState(false);
    const [showNewIngredientModal, setShowNewIngredientModal] = useState(false);

    const [selectedBatchId, setSelectedBatchId] = useState<string>(
        activeBatches[0]?.id ?? ''
    );
    const [batchServings, setBatchServings] = useState('1');

    /** New amount of the edited entry: portions for a meal, grams for an ingredient. */
    const [editServings, setEditServings] = useState(editingScheduled?.servings ?? 1);
    /** Units available for the edited entry. */
    const [editOptions, setEditOptions] = useState<AmountUnitOption[]>(() =>
        editingScheduled?.mealId ? mealUnitOptions(null) : ingredientUnitOptions({})
    );
    const [showEditPicker, setShowEditPicker] = useState(false);
    /** Ingredients of the edited meal and its recipe; null for single ingredients and portions from a batch. */
    const [editIngredientsData, setEditIngredientsData] = useState<ScheduledMealIngredients | null>(null);
    /** Ingredients changed in this window, or null while they are unchanged. */
    const [editRows, setEditRows] = useState<EntryIngredient[] | null>(null);
    const [editDate, setEditDate] = useState(editingScheduled?.scheduledDate ?? date);
    const [editMealType, setEditMealType] = useState<MealType>(
        editingScheduled?.mealType ?? mealType
    );
    const [editTime, setEditTime] = useState(
        editingScheduled?.scheduledTime ? editingScheduled.scheduledTime.slice(0, 5) : ''
    );

    /** Loads recommendations for the slot, leaving out the given meals. */
    const fetchRecommendations = useCallback(
        async (excludeList: string[]) => {
            setRecLoading(true);
            setError('');
            try {
                const res = await axiosClient.post<SingleMealRecommendationResponse>(
                    '/recommendations/single-meal',
                    {
                        date,
                        mealType,
                        replaceScheduledMealId: replaceScheduledMealId ?? undefined,
                        excludeMealIds: excludeList.length > 0 ? excludeList : undefined,
                        mealSource,
                        autoScaleServings: autoScale,
                        servings: 1.0,
                        prioritizePantry,
                        limit: 5,
                    }
                );
                setRecData(res.data);
            } catch (err) {
                setRecData(null);
                const backendMsg = getBackendErrorMessage(err);
                if (backendMsg) {
                    setError(translateBackendMessage(backendMsg, t));
                } else {
                    setError(t('calendar.slot.recommendError'));
                }
            } finally {
                setRecLoading(false);
            }
        },
        [date, mealType, replaceScheduledMealId, mealSource, autoScale, prioritizePantry, t]
    );

    /**
     * Loads new recommendations after a change of the options. The list of excluded meals is left out on
     * purpose, because loading more meals sends its own request.
     */
    useEffect(() => {
        if (activeTab !== 'recommend') return;
        const loadRecommendations = async () => {
            await fetchRecommendations(excludedIds);
        };
        loadRecommendations();
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [activeTab, prioritizePantry, autoScale, mealSource, fetchRecommendations]);

    /**
     * Loads the meals, ingredients and exclusions when the manual choice is opened for the first time.
     * Exclusions only add warnings, so the list works without them.
     */
    useEffect(() => {
        if (activeTab !== 'manual' || meals.length > 0 || ingredients.length > 0) return;

        const fetchCatalog = async () => {
            setCatalogLoading(true);
            try {
                const [mealsRes, ingRes] = await Promise.all([
                    axiosClient.get<Meal[]>('/meals'),
                    axiosClient.get<Ingredient[]>('/ingredients'),
                ]);
                setMeals(mealsRes.data);
                setIngredients(ingRes.data);
            } catch {
                setError(t('calendar.slot.catalogLoadError'));
            } finally {
                setCatalogLoading(false);
            }

            try {
                const exclusionsRes = await axiosClient.get<UserExclusion[]>('/exclusions');
                setExclusions(exclusionsRes.data);
            } catch {
                setExclusions([]);
            }
        };

        fetchCatalog();
    }, [activeTab, meals.length, ingredients.length, t]);

    /** Loads the ingredients or unit weights needed to edit an existing entry. */
    useEffect(() => {
        if (!isEditMode || !editingScheduled) return;
        let cancelled = false;

        const loadEditOptions = async () => {
            try {
                if (editingScheduled.ingredientId) {
                    const res = await axiosClient.get<Ingredient>(
                        `/ingredients/${editingScheduled.ingredientId}`
                    );
                    if (!cancelled) setEditOptions(ingredientUnitOptions(res.data));
                } else if (editingScheduled.mealId) {
                    const res = await axiosClient.get<ScheduledMealIngredients>(
                        `/schedule/${editingScheduled.id}/ingredients`
                    );
                    if (!cancelled && res.data.editable && res.data.ingredients.length > 0) {
                        setEditIngredientsData(res.data);
                        return;
                    }
                    const mealsRes = await axiosClient.get<Meal[]>('/meals');
                    const meal = mealsRes.data.find((m) => m.id === editingScheduled.mealId);
                    if (!cancelled && meal) setEditOptions(mealOptions(meal));
                }
            } catch {
                /** Editing still works in the base unit. */
            }
        };

        loadEditOptions();
        return () => {
            cancelled = true;
        };
    }, [isEditMode, editingScheduled]);

    /** Meals that match the search text, sorted by the displayed name. */
    const filteredMeals = useMemo(() => {
        const q = search.trim().toLowerCase();
        return meals
            .filter(
                (m) =>
                    !q ||
                    m.name.toLowerCase().includes(q) ||
                    (m.nameEn?.toLowerCase().includes(q) ?? false)
            )
            .sort((a, b) =>
                localizedName(a.name, a.nameEn, isEn).localeCompare(
                    localizedName(b.name, b.nameEn, isEn)
                )
            );
    }, [meals, search, isEn]);

    /** Ingredients that match the search text. */
    const filteredIngredients = useMemo(() => {
        return ingredients.filter((ing) => matchesIngredientQuery(ing, search));
    }, [ingredients, search]);

    /** Ids of the excluded tags. */
    const excludedTagIds = useMemo(
        () => new Set(exclusions.map((e) => e.tagId).filter((id): id is string => Boolean(id))),
        [exclusions]
    );

    /** Ids of the excluded ingredients. */
    const excludedIngredientIds = useMemo(
        () => new Set(exclusions.map((e) => e.ingredientId).filter((id): id is string => Boolean(id))),
        [exclusions]
    );

    /** Returns a warning when the ingredient is excluded, or an empty list. */
    const ingredientWarning = (ingredientId: string, name: string, nameEn: string | null | undefined) =>
        excludedIngredientIds.has(ingredientId)
            ? [t('addEntry.warningIngredient', { name: localizedName(name, nameEn, isEn) })]
            : [];

    /**
     * Returns warnings about excluded tags, ingredients and the main ingredient of a meal, by the same rules as
     * in the diary.
     */
    const getMealWarnings = (meal: Meal): string[] => {
        const warnings: string[] = [];
        for (const tag of meal.tags ?? []) {
            if (excludedTagIds.has(tag.id)) {
                warnings.push(t('addEntry.warningTag', { name: localizedName(tag.name, tag.nameEn, isEn) }));
            }
        }
        const checkedIds = new Set<string>();
        for (const mi of meal.ingredients ?? []) {
            if (checkedIds.has(mi.ingredient.id)) continue;
            checkedIds.add(mi.ingredient.id);
            warnings.push(...ingredientWarning(mi.ingredient.id, mi.ingredient.name, mi.ingredient.nameEn));
        }
        if (meal.leadingIngredientId && !checkedIds.has(meal.leadingIngredientId)) {
            warnings.push(
                ...ingredientWarning(
                    meal.leadingIngredientId,
                    meal.leadingIngredientName ?? '',
                    meal.leadingIngredientNameEn
                )
            );
        }
        return warnings;
    };

    /** Returns warnings for a single ingredient. */
    const getIngredientWarnings = (ing: Ingredient): string[] =>
        ingredientWarning(ing.id, ing.name, ing.nameEn);

    /** Label shown next to items that match the user's exclusions. */
    const exclusionBadge = (
        <span className="text-xs px-2 py-0.5 rounded-full bg-red-100 text-red-700 font-semibold shrink-0">
            {t('addEntry.exclusionBadge')}
        </span>
    );

    /** Saves the recommended meal, or puts it in the plan preview. */
    const handlePickRecommendation = async (rec: GeneratedMealSlotResponse) => {
        if (isDraftMode && onDraftSlotSelected) {
            onDraftSlotSelected({ ...rec, mealType });
            return;
        }

        setSaving(true);
        setError('');
        try {
            if (replaceScheduledMealId) {
                await axiosClient.patch(`/schedule/${replaceScheduledMealId}`, {
                    mealId: rec.mealId,
                    servings: rec.servings,
                    ...replaceTimeFields,
                });
            } else {
                await axiosClient.post('/schedule', {
                    mealId: rec.mealId,
                    scheduledDate: date,
                    scheduledTime: slotTime || null,
                    mealType,
                    servings: rec.servings,
                });
            }
            onScheduleChanged();
        } catch (err) {
            const backendMsg = getBackendErrorMessage(err);
            if (backendMsg) {
                setError(backendMsg);
            } else {
                setError(t('calendar.slot.saveError'));
            }
        } finally {
            setSaving(false);
        }
    };

    /** Loads other recommendations, without the meals already shown. */
    const handleLoadMoreRecommendations = () => {
        const currentIds = recData?.recommendations.map((r) => r.mealId) ?? [];
        const nextExcluded = Array.from(new Set([...excludedIds, ...currentIds]));
        setExcludedIds(nextExcluded);
        fetchRecommendations(nextExcluded);
    };

    /** Closes the amount window and returns to the list. */
    const closeManualPicker = () => {
        setSelectedMeal(null);
        setSelectedIngredient(null);
    };

    /** Adds the picked meal with ingredients that could be changed for this entry only. */
    const handleManualMealSubmit = (selection: MealEntrySelection) => {
        if (!selectedMeal) return;
        const data = draftIngredientsData(selectedMeal);
        handleManualSubmit(
            { unit: 'portion', amount: selection.servings, baseQty: selection.servings },
            entryIngredientsPayload(selection.ingredients, data.recipe, data.recipe)
        );
    };

    /** Saves the picked meal or ingredient with the chosen amount, or puts the meal in the plan preview. */
    const handleManualSubmit = async (selection: AmountSelection, ingredientsPayload: EntryIngredientsPayload = {}) => {
        setError('');

        const parsedAmount = toServings(selection, manualSource === 'MEAL');
        if (parsedAmount <= 0) {
            setError(t('calendar.invalidServings'));
            return;
        }

        if (manualSource === 'MEAL') {
            if (!selectedMeal) return;

            if (isDraftMode && onDraftSlotSelected) {
                const perServing = calcMealPerServing(selectedMeal);
                onDraftSlotSelected({
                    mealType,
                    mealId: selectedMeal.id,
                    mealName: selectedMeal.name,
                    mealNameEn: selectedMeal.nameEn,
                    servings: parsedAmount,
                    leadingIngredientId: selectedMeal.leadingIngredientId ?? null,
                    leadingIngredientName: selectedMeal.leadingIngredientName ?? null,
                    leadingIngredientNameEn: selectedMeal.leadingIngredientNameEn ?? null,
                    calories: round1(perServing.calories * parsedAmount),
                    protein: round1(perServing.protein * parsedAmount),
                    fats: round1(perServing.fats * parsedAmount),
                    carbs: round1(perServing.carbs * parsedAmount),
                    totalScore: 0,
                    nutritionScore: 0,
                    pantryScore: 0,
                    recencyScore: 0,
                    matchedPantryIngredients: [],
                    expiringSoonIngredients: [],
                    ingredients: [],
                });
                return;
            }

            setSaving(true);
            try {
                if (replaceScheduledMealId) {
                    await axiosClient.patch(`/schedule/${replaceScheduledMealId}`, {
                        mealId: selectedMeal.id,
                        servings: parsedAmount,
                        ...replaceTimeFields,
                        ...ingredientsPayload,
                    });
                } else {
                    await axiosClient.post('/schedule', {
                        mealId: selectedMeal.id,
                        scheduledDate: date,
                        scheduledTime: slotTime || null,
                        mealType,
                        servings: parsedAmount,
                        ...ingredientsPayload,
                    });
                }
                onScheduleChanged();
            } catch {
                closeManualPicker();
                setError(t('calendar.slot.saveError'));
            } finally {
                setSaving(false);
            }
        } else {
            if (!selectedIngredient || isDraftMode) return;
            setSaving(true);
            try {
                if (replaceScheduledMealId) {
                    await axiosClient.patch(`/schedule/${replaceScheduledMealId}`, {
                        ingredientId: selectedIngredient.id,
                        servings: parsedAmount,
                        ...replaceTimeFields,
                    });
                } else {
                    await axiosClient.post('/schedule', {
                        ingredientId: selectedIngredient.id,
                        scheduledDate: date,
                        scheduledTime: slotTime || null,
                        mealType,
                        servings: parsedAmount,
                    });
                }
                onScheduleChanged();
            } catch {
                closeManualPicker();
                setError(t('calendar.slot.saveError'));
            } finally {
                setSaving(false);
            }
        }
    };

    /** Assigns portions of a cooked batch to the slot. */
    const handleBatchSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        const parsed = parseFloat(batchServings);
        if (!selectedBatchId || Number.isNaN(parsed) || parsed <= 0) {
            setError(t('calendar.invalidServings'));
            return;
        }

        setSaving(true);
        try {
            await axiosClient.post(`/meal-prep/${selectedBatchId}/assign`, {
                scheduledDate: date,
                scheduledTime: slotTime || null,
                mealType,
                servings: parsed,
            });
            onScheduleChanged();
        } catch (err) {
            const backendMsg = getBackendErrorMessage(err);
            if (backendMsg) {
                setError(backendMsg);
            } else {
                setError(t('calendar.slot.saveError'));
            }
        } finally {
            setSaving(false);
        }
    };

    /** True when the ingredients of the edited entry differ from the recipe. */
    const editIngredientChanged = Boolean(
        editIngredientsData &&
        (editRows ? !sameIngredients(editRows, editIngredientsData.recipe) : editIngredientsData.ingredientsChanged)
    );
    /** Nutrition values of the edited entry for the chosen amount and ingredients. */
    const editSummary = useMemo(() => {
        if (editIngredientsData) {
            return entryNutrition(editRows ?? editIngredientsData.ingredients, editServings);
        }
        const base = editingScheduled?.servings || 1;
        const factor = editServings / base;
        return {
            calories: (editingScheduled?.calories ?? 0) * factor,
            protein: (editingScheduled?.protein ?? 0) * factor,
            fat: (editingScheduled?.fats ?? 0) * factor,
            carbs: (editingScheduled?.carbs ?? 0) * factor,
            grams: 0,
        };
    }, [editIngredientsData, editRows, editServings, editingScheduled]);

    /** Saves the changes of the edited entry. */
    const handleEditSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        if (!editingScheduled) return;
        setError('');

        const parsed = editServings;
        if (!Number.isFinite(parsed) || parsed <= 0) {
            setError(t('calendar.invalidServings'));
            return;
        }

        setSaving(true);
        try {
            await axiosClient.patch(`/schedule/${editingScheduled.id}`, {
                servings: parsed,
                scheduledDate: editDate,
                mealType: editMealType,
                scheduledTime: editTime || null,
                clearScheduledTime: !editTime,
                ...(editIngredientsData && editRows
                    ? entryIngredientsPayload(
                        editRows,
                        editIngredientsData.ingredients,
                        editIngredientsData.recipe
                    )
                    : {}),
            });
            onScheduleChanged();
        } catch {
            setError(t('calendar.slot.saveError'));
        } finally {
            setSaving(false);
        }
    };

    return (
        <>
            <div
                onClick={onClose}
                className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4"
            >
                <div
                    onClick={(e) => e.stopPropagation()}
                    className="bg-white rounded-xl shadow-xl w-full max-w-xl max-h-[88vh] flex flex-col overflow-hidden"
                >
                    <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
                        <div>
                            <h3 className="text-lg font-bold text-gray-800">
                                {isEditMode
                                    ? t('calendar.slot.editTitle')
                                    : replaceScheduledMealId || isDraftMode
                                        ? t('calendar.slot.replaceTitle')
                                        : t('calendar.slot.addTitle')}
                            </h3>
                            <p className="text-xs text-gray-500">
                                {formattedDate} · {t(`mealTypes.${mealType}`)}
                            </p>
                        </div>
                        <button
                            type="button"
                            onClick={onClose}
                            aria-label={t('common.cancel')}
                            className="text-gray-400 hover:text-gray-700 text-2xl leading-none px-2 cursor-pointer"
                        >
                            ×
                        </button>
                    </div>

                    {!isEditMode && (
                        <div className="px-6 pt-4">
                            <div className="flex gap-1.5 bg-gray-100 p-1 rounded-lg">
                                <button
                                    type="button"
                                    onClick={() => setActiveTab('recommend')}
                                    className={`flex-1 py-2 rounded-md text-xs sm:text-sm font-semibold transition cursor-pointer ${
                                        activeTab === 'recommend'
                                            ? 'bg-white text-emerald-700 shadow-sm'
                                            : 'text-gray-600 hover:text-gray-800'
                                    }`}
                                >
                                <span className="inline-flex items-center justify-center gap-1.5">
                                    <DiceIcon />
                                    {t('calendar.slot.tabRecommend')}
                                </span>
                                </button>
                                <button
                                    type="button"
                                    onClick={() => setActiveTab('manual')}
                                    className={`flex-1 py-2 rounded-md text-xs sm:text-sm font-semibold transition cursor-pointer ${
                                        activeTab === 'manual'
                                            ? 'bg-white text-emerald-700 shadow-sm'
                                            : 'text-gray-600 hover:text-gray-800'
                                    }`}
                                >
                                    {t('calendar.slot.tabManual')}
                                </button>
                                {!isDraftMode && !replaceScheduledMealId && activeBatches.length > 0 && (
                                    <button
                                        type="button"
                                        onClick={() => setActiveTab('batch')}
                                        className={`flex-1 py-2 rounded-md text-xs sm:text-sm font-semibold transition cursor-pointer ${
                                            activeTab === 'batch'
                                                ? 'bg-white text-emerald-700 shadow-sm'
                                                : 'text-gray-600 hover:text-gray-800'
                                        }`}
                                    >
                                        {t('calendar.slot.tabBatch')} ({activeBatches.length})
                                    </button>
                                )}
                            </div>
                        </div>
                    )}

                    {!isEditMode && !isDraftMode && (
                        <div className="px-6 pt-3">
                            <OptionalTimeField value={slotTime} onChange={setSlotTime} />
                        </div>
                    )}

                    <div className="px-6 py-4 flex-1 overflow-y-auto flex flex-col gap-4">
                        {error && (
                            <p className="text-red-600 text-sm bg-red-50 border border-red-200 rounded p-2.5">
                                {error}
                            </p>
                        )}

                        {isEditMode && editingScheduled && (
                            <form onSubmit={handleEditSubmit} className="flex flex-col gap-4">
                                <div className="p-3 bg-gray-50 border border-gray-200 rounded-lg">
                                    <div className="font-semibold text-gray-800">
                                        {localizedName(editingScheduled.name, editingScheduled.nameEn, isEn)}
                                    </div>
                                    <div className="text-xs text-gray-500 mt-0.5">
                                        {Math.round(editSummary.calories)} kcal ·{' '}
                                        {editIngredientChanged && (
                                            <>
                                            <span className="text-emerald-700">
                                                {t('entryIngredients.changed')}
                                            </span>{' '}
                                                ·{' '}
                                            </>
                                        )}
                                        {t('macros.proteinShort')} {round1(editSummary.protein)}g ·{' '}
                                        {t('macros.fatShort')} {round1(editSummary.fat)}g ·{' '}
                                        {t('macros.carbsShort')} {round1(editSummary.carbs)}g
                                    </div>
                                </div>

                                <div className="block">
                                <span className="block text-xs font-bold text-gray-600 mb-1">
                                    {t('amountPicker.amount')}
                                </span>
                                    <button
                                        type="button"
                                        onClick={() => setShowEditPicker(true)}
                                        className="w-full border border-gray-300 p-2 rounded-lg text-sm text-left flex items-center justify-between gap-2 hover:border-emerald-500 cursor-pointer"
                                    >
                                    <span>
                                        {round2(editServings)}{' '}
                                        {t(unitLabelKey(editingScheduled.mealId ? 'portion' : 'g'))}
                                    </span>
                                        <span className="text-xs text-emerald-700 font-semibold">
                                        {t('amountPicker.change')}
                                    </span>
                                    </button>
                                </div>

                                <div className="grid grid-cols-2 gap-3">
                                    <label className="block">
                                    <span className="block text-xs font-bold text-gray-600 mb-1">
                                        {t('calendar.slot.dateLabel')}
                                    </span>
                                        <input
                                            type="date"
                                            value={editDate}
                                            onChange={(e) => setEditDate(e.target.value)}
                                            className="w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                            required
                                        />
                                    </label>

                                    <label className="block">
                                    <span className="block text-xs font-bold text-gray-600 mb-1">
                                        {t('calendar.slot.mealTypeLabel')}
                                    </span>
                                        <select
                                            value={editMealType}
                                            onChange={(e) => setEditMealType(e.target.value as MealType)}
                                            className="w-full border border-gray-300 bg-white p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                        >
                                            {ALL_MEAL_TYPES.map((mt) => (
                                                <option key={mt} value={mt}>
                                                    {t(`mealTypes.${mt}`)}
                                                </option>
                                            ))}
                                        </select>
                                    </label>
                                </div>

                                <OptionalTimeField value={editTime} onChange={setEditTime} />

                                <div className="flex justify-end gap-2 pt-2 border-t border-gray-100">
                                    <button
                                        type="button"
                                        onClick={onClose}
                                        className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-200 hover:bg-gray-300 transition cursor-pointer"
                                    >
                                        {t('common.cancel')}
                                    </button>
                                    <button
                                        type="submit"
                                        disabled={saving}
                                        className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition disabled:opacity-50 cursor-pointer"
                                    >
                                        {t('common.save')}
                                    </button>
                                </div>
                            </form>
                        )}

                        {!isEditMode && activeTab === 'recommend' && (
                            <div className="flex flex-col gap-3">
                                <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                                    <div className="flex flex-wrap items-center gap-3">
                                        <select
                                            value={mealSource}
                                            onChange={(e) => {
                                                setExcludedIds(draftSlot ? [draftSlot.mealId] : []);
                                                const next = e.target.value as MealSource;
                                                savePreferredMealSource(next);
                                                setMealSource(next);
                                            }}
                                            className="border border-gray-300 bg-white px-2 py-1 rounded text-xs text-gray-700 focus:outline-none focus:border-emerald-500 cursor-pointer"
                                        >
                                            {MEAL_SOURCES.map((src) => (
                                                <option key={src} value={src}>
                                                    {t(`calendar.generate.sources.${src}`)}
                                                </option>
                                            ))}
                                        </select>

                                        <label className="flex items-center gap-1.5 cursor-pointer text-gray-700">
                                            <input
                                                type="checkbox"
                                                checked={prioritizePantry}
                                                onChange={(e) => setPrioritizePantry(e.target.checked)}
                                                className="accent-emerald-600"
                                            />
                                            {t('calendar.slot.zeroWasteShort')}
                                        </label>
                                        <label className="flex items-center gap-1.5 cursor-pointer text-gray-700">
                                            <input
                                                type="checkbox"
                                                checked={autoScale}
                                                onChange={(e) => setAutoScale(e.target.checked)}
                                                className="accent-emerald-600"
                                            />
                                            {t('calendar.slot.autoScaleShort')}
                                        </label>
                                    </div>

                                    <button
                                        type="button"
                                        onClick={handleLoadMoreRecommendations}
                                        disabled={recLoading}
                                        className="text-emerald-700 font-semibold hover:underline cursor-pointer disabled:opacity-50"
                                    >
                                        ↻ {t('calendar.slot.moreOptions')}
                                    </button>
                                </div>

                                {recData && (
                                    <div className="grid grid-cols-2 gap-2 text-xs bg-emerald-50 border border-emerald-100 rounded-lg p-2.5">
                                        <div>
                                        <span className="text-gray-500">
                                            {t('calendar.slot.remainingDay')}:
                                        </span>{' '}
                                            <strong className="text-gray-800">
                                                {Math.round(recData.remainingDailyCalories)} kcal
                                            </strong>
                                        </div>
                                        <div>
                                        <span className="text-gray-500">
                                            {t('calendar.slot.slotTarget')}:
                                        </span>{' '}
                                            <strong className="text-emerald-700">
                                                {Math.round(recData.slotTargetCalories)} kcal
                                            </strong>
                                        </div>
                                    </div>
                                )}

                                {recData?.warnings && recData.warnings.length > 0 && (
                                    <div className="text-xs text-amber-800 bg-amber-50 border border-amber-200 rounded-lg p-2.5">
                                        {recData.warnings.map((w) => translatePlanWarning(w, t)).join(' · ')}
                                    </div>
                                )}

                                {recLoading ? (
                                    <p className="text-sm text-gray-500 text-center py-6">
                                        {t('common.loading')}
                                    </p>
                                ) : !recData || recData.recommendations.length === 0 ? (
                                    <div className="text-center py-6 flex flex-col items-center gap-2">
                                        <p className="text-sm text-gray-500">
                                            {t('calendar.slot.noRecommendations')}
                                        </p>
                                        {excludedIds.length > 0 && (
                                            <button
                                                type="button"
                                                onClick={() => {
                                                    setExcludedIds([]);
                                                    fetchRecommendations([]);
                                                }}
                                                className="text-xs text-emerald-700 font-semibold hover:underline cursor-pointer"
                                            >
                                                {t('calendar.slot.resetSkipped')}
                                            </button>
                                        )}
                                    </div>
                                ) : (
                                    <div className="flex flex-col gap-2">
                                        {recData.recommendations.map((rec) => (
                                            <div
                                                key={rec.mealId}
                                                className="p-3 rounded-lg border border-gray-200 hover:border-emerald-400 transition flex items-center justify-between gap-3"
                                            >
                                                <div className="min-w-0 flex-1">
                                                    <div className="font-semibold text-sm text-gray-800 flex flex-wrap items-center gap-1.5">
                                                        <span>{localizedName(rec.mealName, rec.mealNameEn, isEn)}</span>
                                                        <span className="text-xs font-normal text-gray-500">
                                                        ({round1(rec.servings)} {t('units.portion')})
                                                    </span>
                                                    </div>
                                                    <div className="text-xs text-gray-500 mt-0.5">
                                                        <strong className="text-emerald-700">
                                                            {Math.round(rec.calories)} kcal
                                                        </strong>{' '}
                                                        · {t('macros.proteinShort')} {round1(rec.protein)}g ·{' '}
                                                        {t('macros.fatShort')} {round1(rec.fats)}g ·{' '}
                                                        {t('macros.carbsShort')} {round1(rec.carbs)}g
                                                    </div>
                                                    {(rec.expiringSoonIngredients?.length > 0 ||
                                                        rec.matchedPantryIngredients?.length > 0) && (
                                                        <div className="flex flex-wrap gap-1 mt-1.5">
                                                            {rec.expiringSoonIngredients?.length > 0 && (
                                                                <span className="text-[11px] px-2 py-0.5 rounded-full bg-amber-100 text-amber-800 font-semibold">
                                                                Zero Waste: {rec.expiringSoonIngredients.join(', ')}
                                                            </span>
                                                            )}
                                                            {rec.matchedPantryIngredients?.length > 0 &&
                                                                rec.expiringSoonIngredients?.length === 0 && (
                                                                    <span className="text-[11px] px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700">
                                                                    {t('calendar.slot.fromPantry')}:{' '}
                                                                        {rec.matchedPantryIngredients.join(', ')}
                                                                </span>
                                                                )}
                                                        </div>
                                                    )}
                                                </div>
                                                <button
                                                    type="button"
                                                    disabled={saving}
                                                    onClick={() => handlePickRecommendation(rec)}
                                                    className="px-3.5 py-1.5 rounded-lg text-xs font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition shrink-0 cursor-pointer disabled:opacity-50"
                                                >
                                                    {t('calendar.slot.choose')}
                                                </button>
                                            </div>
                                        ))}
                                    </div>
                                )}
                            </div>
                        )}

                        {!isEditMode && activeTab === 'manual' && (
                            <div className="flex flex-col gap-3">
                                {!isDraftMode && (
                                    <div className="flex gap-2">
                                        <button
                                            type="button"
                                            onClick={() => {
                                                setManualSource('MEAL');
                                                setSelectedIngredient(null);
                                            }}
                                            className={`px-3 py-1 rounded text-xs font-semibold cursor-pointer ${
                                                manualSource === 'MEAL'
                                                    ? 'bg-emerald-600 text-white'
                                                    : 'bg-gray-100 text-gray-700'
                                            }`}
                                        >
                                            {t('addEntry.tabMeals', { number: meals.length })}
                                        </button>
                                        <button
                                            type="button"
                                            onClick={() => {
                                                setManualSource('INGREDIENT');
                                                setSelectedMeal(null);
                                            }}
                                            className={`px-3 py-1 rounded text-xs font-semibold cursor-pointer ${
                                                manualSource === 'INGREDIENT'
                                                    ? 'bg-emerald-600 text-white'
                                                    : 'bg-gray-100 text-gray-700'
                                            }`}
                                        >
                                            {t('addEntry.tabIngredients', { number: ingredients.length })}
                                        </button>
                                    </div>
                                )}

                                <input
                                    type="text"
                                    placeholder={
                                        manualSource === 'MEAL'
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
                                        manualSource === 'MEAL'
                                            ? setShowNewMealModal(true)
                                            : setShowNewIngredientModal(true)
                                    }
                                    className="self-end text-xs font-semibold text-emerald-700 hover:underline cursor-pointer"
                                >
                                    + {manualSource === 'MEAL' ? t('meals.add') : t('ingredients.add')}
                                </button>

                                <div className="max-h-52 overflow-y-auto border border-gray-200 rounded-lg divide-y divide-gray-100">
                                    {catalogLoading ? (
                                        <p className="p-4 text-xs text-gray-500 text-center">
                                            {t('common.loading')}
                                        </p>
                                    ) : manualSource === 'MEAL' ? (
                                        filteredMeals.length === 0 ? (
                                            <p className="p-4 text-xs text-gray-400 text-center">
                                                {t('addEntry.noMeals')}
                                            </p>
                                        ) : (
                                            filteredMeals.map((m) => {
                                                const ps = calcMealPerServing(m);
                                                const active = selectedMeal?.id === m.id;
                                                return (
                                                    <button
                                                        key={m.id}
                                                        type="button"
                                                        onClick={() => setSelectedMeal(m)}
                                                        className={`w-full text-left px-3 py-2.5 text-sm flex items-center justify-between gap-2 transition cursor-pointer ${
                                                            active
                                                                ? 'bg-emerald-50 text-emerald-800 font-semibold'
                                                                : 'hover:bg-gray-50 text-gray-700'
                                                        }`}
                                                    >
                                                    <span className="flex items-center gap-2 min-w-0">
                                                        <span className="truncate">{localizedName(m.name, m.nameEn, isEn)}</span>
                                                        {getMealWarnings(m).length > 0 && exclusionBadge}
                                                    </span>
                                                        <span className="text-xs font-bold text-emerald-700 shrink-0">
                                                        {Math.round(ps.calories)} kcal
                                                    </span>
                                                    </button>
                                                );
                                            })
                                        )
                                    ) : filteredIngredients.length === 0 ? (
                                        <p className="p-4 text-xs text-gray-400 text-center">
                                            {t('addEntry.noIngredients')}
                                        </p>
                                    ) : (
                                        filteredIngredients.map((ing) => {
                                            const active = selectedIngredient?.id === ing.id;
                                            return (
                                                <button
                                                    key={ing.id}
                                                    type="button"
                                                    onClick={() => setSelectedIngredient(ing)}
                                                    className={`w-full text-left px-3 py-2.5 text-sm flex items-center justify-between gap-2 transition cursor-pointer ${
                                                        active
                                                            ? 'bg-emerald-50 text-emerald-800 font-semibold'
                                                            : 'hover:bg-gray-50 text-gray-700'
                                                    }`}
                                                >
                                                <span className="flex items-center gap-2 min-w-0">
                                                    <span className="truncate">
                                                        {isEn && ing.nameEn ? ing.nameEn : ing.name}
                                                    </span>
                                                    {getIngredientWarnings(ing).length > 0 && exclusionBadge}
                                                </span>
                                                    <span className="text-xs font-bold text-emerald-700 shrink-0">
                                                    {Math.round(ing.calories100g ?? 0)} kcal/100g
                                                </span>
                                                </button>
                                            );
                                        })
                                    )}
                                </div>

                            </div>
                        )}

                        {!isEditMode && activeTab === 'batch' && (
                            <form onSubmit={handleBatchSubmit} className="flex flex-col gap-4">
                                <div className="flex flex-col gap-2">
                                    {activeBatches.map((b) => (
                                        <label
                                            key={b.id}
                                            className={`p-3 rounded-lg border flex items-center justify-between gap-3 cursor-pointer transition ${
                                                selectedBatchId === b.id
                                                    ? 'border-emerald-600 bg-emerald-50'
                                                    : 'border-gray-200 hover:border-emerald-400'
                                            }`}
                                        >
                                            <div className="flex items-center gap-2.5">
                                                <input
                                                    type="radio"
                                                    name="batch"
                                                    checked={selectedBatchId === b.id}
                                                    onChange={() => setSelectedBatchId(b.id)}
                                                    className="accent-emerald-600"
                                                />
                                                <div>
                                                    <div className="font-semibold text-sm text-gray-800">
                                                        {localizedName(b.mealName, b.mealNameEn, isEn)}
                                                    </div>
                                                    <div className="text-xs text-gray-500">
                                                        {t('calendar.prep.cookedOn')}: {b.cookedDate} ·{' '}
                                                        {Math.round(b.caloriesPerServing)} kcal /{' '}
                                                        {t('units.portion')}
                                                    </div>
                                                </div>
                                            </div>
                                            <span className="text-xs px-2 py-0.5 rounded-full bg-emerald-100 text-emerald-800 font-semibold shrink-0">
                                            {t('calendar.prep.remainingShort', {
                                                rem: round1(b.remainingServings),
                                                total: round1(b.totalServings),
                                            })}
                                        </span>
                                        </label>
                                    ))}
                                </div>

                                <div className="flex items-end justify-between gap-3 pt-2 border-t border-gray-100">
                                    <label className="flex-1">
                                    <span className="block text-xs font-bold text-gray-600 mb-1">
                                        {t('addEntry.servings')}
                                    </span>
                                        <input
                                            type="number"
                                            step="any"
                                            min="0.1"
                                            value={batchServings}
                                            onChange={(e) => setBatchServings(e.target.value)}
                                            className="w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                            required
                                        />
                                    </label>
                                    <button
                                        type="submit"
                                        disabled={saving || !selectedBatchId}
                                        className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition disabled:opacity-50 cursor-pointer"
                                    >
                                        {t('calendar.prep.assign')}
                                    </button>
                                </div>
                            </form>
                        )}
                    </div>
                </div>
            </div>

            {!isEditMode && selectedMeal && !isDraftMode && selectedMeal.ingredients.length > 0 && (
                <MealEntryModal
                    key={selectedMeal.id}
                    title={localizedName(selectedMeal.name, selectedMeal.nameEn, isEn)}
                    subtitle={t(`mealTypes.${mealType}`)}
                    data={draftIngredientsData(selectedMeal)}
                    initialServings={1}
                    warnings={getMealWarnings(selectedMeal)}
                    confirmLabel={t('common.save')}
                    saving={saving}
                    onConfirm={handleManualMealSubmit}
                    onClose={closeManualPicker}
                />
            )}

            {!isEditMode && selectedMeal && (isDraftMode || selectedMeal.ingredients.length === 0) && (
                <AmountPickerModal
                    key={selectedMeal.id}
                    title={localizedName(selectedMeal.name, selectedMeal.nameEn, isEn)}
                    subtitle={`${Math.round(calcMealPerServing(selectedMeal).calories)} kcal / ${t('units.portion')}`}
                    options={mealOptions(selectedMeal)}
                    nutritionPerBase={{
                        calories: calcMealPerServing(selectedMeal).calories,
                        protein: calcMealPerServing(selectedMeal).protein,
                        fat: calcMealPerServing(selectedMeal).fats,
                        carbs: calcMealPerServing(selectedMeal).carbs,
                    }}
                    initialUnit="portion"
                    initialAmount={1}
                    warnings={getMealWarnings(selectedMeal)}
                    confirmLabel={t('common.save')}
                    saving={saving}
                    onConfirm={handleManualSubmit}
                    onClose={closeManualPicker}
                />
            )}

            {!isEditMode && selectedIngredient && (
                <AmountPickerModal
                    key={selectedIngredient.id}
                    title={localizedName(selectedIngredient.name, selectedIngredient.nameEn, isEn)}
                    subtitle={`${Math.round(selectedIngredient.calories100g ?? 0)} kcal / 100 g`}
                    options={ingredientUnitOptions(selectedIngredient)}
                    nutritionPerBase={{
                        calories: (selectedIngredient.calories100g ?? 0) / 100,
                        protein: (selectedIngredient.protein100g ?? 0) / 100,
                        fat: (selectedIngredient.fats100g ?? 0) / 100,
                        carbs: (selectedIngredient.carbs100g ?? 0) / 100,
                    }}
                    initialUnit={defaultIngredientSelection(ingredientUnitOptions(selectedIngredient)).unit}
                    initialAmount={defaultIngredientSelection(ingredientUnitOptions(selectedIngredient)).amount}
                    warnings={getIngredientWarnings(selectedIngredient)}
                    confirmLabel={t('common.save')}
                    saving={saving}
                    onConfirm={handleManualSubmit}
                    onClose={closeManualPicker}
                />
            )}

            {isEditMode && editingScheduled && showEditPicker && editIngredientsData && (
                <MealEntryModal
                    title={localizedName(editingScheduled.name, editingScheduled.nameEn, isEn)}
                    data={editIngredientsData}
                    initialServings={editServings}
                    initialIngredients={editRows ?? undefined}
                    confirmLabel={t('amountPicker.apply')}
                    onConfirm={(selection) => {
                        setEditServings(selection.servings);
                        setEditRows(selection.ingredients);
                        setShowEditPicker(false);
                    }}
                    onClose={() => setShowEditPicker(false)}
                />
            )}

            {isEditMode && editingScheduled && showEditPicker && !editIngredientsData && (
                <AmountPickerModal
                    title={localizedName(editingScheduled.name, editingScheduled.nameEn, isEn)}
                    options={editOptions}
                    nutritionPerBase={{
                        calories: editingScheduled.calories / (editingScheduled.servings || 1),
                        protein: editingScheduled.protein / (editingScheduled.servings || 1),
                        fat: editingScheduled.fats / (editingScheduled.servings || 1),
                        carbs: editingScheduled.carbs / (editingScheduled.servings || 1),
                    }}
                    initialUnit={bestUnitFor(editServings, editOptions).unit}
                    initialAmount={bestUnitFor(editServings, editOptions).amount}
                    confirmLabel={t('amountPicker.apply')}
                    onConfirm={(selection) => {
                        setEditServings(toServings(selection, Boolean(editingScheduled.mealId)));
                        setShowEditPicker(false);
                    }}
                    onClose={() => setShowEditPicker(false)}
                />
            )}

            {showNewMealModal && (
                <MealFormModal
                    onClose={() => setShowNewMealModal(false)}
                    onSaved={(created: Meal) => {
                        setMeals((prev) => [created, ...prev.filter((m) => m.id !== created.id)]);
                        setShowNewMealModal(false);
                        setSearch(created.name);
                        setSelectedMeal(created);
                    }}
                />
            )}

            {showNewIngredientModal && (
                <IngredientFormModal
                    onClose={() => setShowNewIngredientModal(false)}
                    onSaved={(created: Ingredient) => {
                        setIngredients((prev) => [created, ...prev.filter((i) => i.id !== created.id)]);
                        setShowNewIngredientModal(false);
                        setSearch(created.name);
                        setSelectedIngredient(created);
                    }}
                />
            )}
        </>
    );
}
