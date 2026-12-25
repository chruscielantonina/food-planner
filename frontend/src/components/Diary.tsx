import { useState, useEffect, useMemo, useCallback, useRef } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import axios from 'axios';
import type { TFunction } from 'i18next';
import axiosClient from '../api/axiosClient';
import AddEntryModal from './AddEntryModal';
import ProfileOnboardingModal from './ProfileOnboardingModal';
import NutritionProgressBar from './NutritionProgressBar';
import AmountPickerModal, { type NutritionValues } from './AmountPickerModal';
import PantryConsumeModal from './PantryConsumeModal';
import MealEntryModal, { type MealEntrySelection } from './MealEntryModal';
import {
    hasPantryConsumption,
    type PantryConsumeSkipped,
    type PantryConsumptionPreview,
} from '../types/pantry';
import { localizedName } from '../utils/localizedName';
import {
    approxPieces,
    entryIngredientsPayload,
    formatGrams,
    formatHalves,
} from '../utils/entryIngredients';
import {
    bestUnitFor,
    ingredientUnitOptions,
    mealPortionWeightG,
    mealUnitOptions,
    round2,
    type AmountSelection,
    type AmountUnitOption,
} from '../utils/amountUnits';
import type { Ingredient } from '../types/ingredient';
import type { Meal } from '../types/meal';
import type {
    DiaryEntry,
    DietProfileSummary,
    MealType,
    UserExclusion,
} from '../types/diary';
import {
    isScheduledMealEaten,
    type DailyBalanceResponse,
    type ScheduledMealIngredients,
    type ScheduledMealResponse,
} from '../types/calendar';

/**
 * Diary entry prepared for display. It is a scheduled meal that was moved to the diary, because the diary and
 * the calendar share the same data in the database.
 */
interface DiaryRow {
    /** Unique identifier of the entry. */
    id: string;
    /** Meal type the entry belongs to. */
    mealType: MealType;
    /** Id of the meal, or null when the entry is a single ingredient. */
    mealId: string | null;
    /** Id of the ingredient, or null when the entry is a meal. */
    ingredientId: string | null;
    /** Name in the interface language. */
    name: string;
    /** Eaten amount in the given unit. */
    quantity: number;
    /** Unit of the amount: `portion` for meals, usually `g` for ingredients. */
    unit: string;
    /** Energy value of the entry in kcal. */
    calories: number;
    /** Protein in grams. */
    protein: number;
    /** Fat in grams. */
    fat: number;
    /** Carbohydrates in grams. */
    carbs: number;
    /** True when added directly in the diary, false when moved here from the calendar. */
    addedInDiary: boolean;
    /** True when the meal's ingredients were changed for this entry only. */
    ingredientsChanged: boolean;
    /** Unrounded nutrition of one gram (ingredients) or one portion (meals). */
    perBase: NutritionValues;
}

/** State of the amount picker opened for an existing diary entry. */
interface EditingAmount {
    /** Entry that is being edited. */
    row: DiaryRow;
    /** Units available for the entry. */
    options: AmountUnitOption[];
}

/** State of the meal editor opened for an existing diary entry with its ingredients. */
interface EditingMeal {
    /** Entry that is being edited. */
    row: DiaryRow;
    /** Ingredients of the entry and the recipe of its meal. */
    data: ScheduledMealIngredients;
}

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
 * Converts a scheduled meal to a diary row.
 *
 * @param item - the scheduled meal from the backend
 * @param isEn - true when the interface is in English
 * @returns the row with rounded values
 */
function toDiaryRow(item: ScheduledMealResponse, isEn: boolean): DiaryRow {
    const base = item.servings > 0 ? item.servings : 1;
    return {
        id: item.id,
        mealType: item.mealType,
        mealId: item.mealId,
        ingredientId: item.ingredientId,
        name: localizedName(item.name, item.nameEn, isEn),
        quantity: round2(item.servings),
        unit: item.mealId ? 'portion' : item.unit || 'g',
        calories: Math.round(item.calories),
        protein: round1(item.protein),
        fat: round1(item.fats),
        carbs: round1(item.carbs),
        addedInDiary: Boolean(item.addedInDiary),
        ingredientsChanged: Boolean(item.ingredientsChanged),
        perBase: {
            calories: item.calories / base,
            protein: item.protein / base,
            fat: item.fats / base,
            carbs: item.carbs / base,
        },
    };
}

/**
 * Loads the units that can be used to edit an entry: portion, package and piece weights of an ingredient or the
 * portion weight of a meal. Falls back to the base unit when loading fails.
 *
 * @param row - the entry to edit
 * @returns the available units
 */
async function loadUnitOptions(row: DiaryRow): Promise<AmountUnitOption[]> {
    try {
        if (row.ingredientId) {
            const res = await axiosClient.get<Ingredient>(`/ingredients/${row.ingredientId}`);
            return ingredientUnitOptions(res.data);
        }
        if (row.mealId) {
            const res = await axiosClient.get<Meal[]>('/meals');
            const meal = res.data.find((m) => m.id === row.mealId);
            return mealUnitOptions(
                meal
                    ? mealPortionWeightG(
                        meal.ingredients.map((mi) => mi.weightG),
                        meal.defaultServings
                    )
                    : null
            );
        }
    } catch {
        /** Editing still works in the base unit. */
    }
    return row.mealId ? mealUnitOptions(null) : ingredientUnitOptions({});
}

/** All meal types in the order of the day. */
const ALL_MEAL_TYPES: MealType[] = [
    'BREAKFAST',
    'SECOND_BREAKFAST',
    'LUNCH',
    'SNACK',
    'DINNER',
];

/** Key in `sessionStorage` that remembers the login for which the profile wizard was skipped. */
const ONBOARDING_SKIPPED_TOKEN_KEY = 'diet_onboarding_skipped_token';

/**
 * Checks the role stored in the login token.
 *
 * @returns true when the logged-in user is an administrator
 */
function isCurrentUserAdmin(): boolean {
    const token = localStorage.getItem('jwt_token');
    if (!token) return false;

    try {
        const payloadBase64 = token.split('.')[1];
        const normalized = payloadBase64.replace(/-/g, '+').replace(/_/g, '/');
        const payload = JSON.parse(atob(normalized)) as {
            role?: string;
            roles?: string[];
            authorities?: (string | { authority?: string })[];
        };

        const isAdminValue = (val?: string) =>
            val === 'ADMIN' || val === 'ROLE_ADMIN';

        if (isAdminValue(payload.role)) return true;
        if (Array.isArray(payload.roles) && payload.roles.some(isAdminValue)) return true;
        if (
            Array.isArray(payload.authorities) &&
            payload.authorities.some((item) =>
                typeof item === 'string' ? isAdminValue(item) : isAdminValue(item?.authority)
            )
        ) {
            return true;
        }

        return false;
    } catch {
        return false;
    }
}

/**
 * Checks if the profile wizard was already skipped since the last login.
 *
 * @returns true when the wizard should not be shown again
 */
function isOnboardingSkippedForCurrentLogin(): boolean {
    const currentToken = localStorage.getItem('jwt_token');
    if (!currentToken) return false;
    return sessionStorage.getItem(ONBOARDING_SKIPPED_TOKEN_KEY) === currentToken;
}

/** Remembers that the profile wizard was skipped, until the next login. */
function markOnboardingSkippedForCurrentLogin(): void {
    const currentToken = localStorage.getItem('jwt_token');
    if (currentToken) {
        sessionStorage.setItem(ONBOARDING_SKIPPED_TOKEN_KEY, currentToken);
    }
}

/**
 * Converts a date to the `YYYY-MM-DD` format in local time.
 *
 * @param date - the date to convert
 * @returns the date as text
 */
function toDateKey(date: Date): string {
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, '0');
    const day = String(date.getDate()).padStart(2, '0');
    return `${year}-${month}-${day}`;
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
 * Formats the selected day for the heading, adding "today", "yesterday" or "tomorrow" when it applies.
 *
 * @param date - the selected day
 * @param locale - the locale used to format the date
 * @param t - the translation function
 * @returns the text of the heading
 */
function formatDateHeading(date: Date, locale: string, t: TFunction): string {
    const todayKey = toDateKey(new Date());
    const yesterdayKey = toDateKey(addDays(new Date(), -1));
    const tomorrowKey = toDateKey(addDays(new Date(), 1));
    const currentKey = toDateKey(date);

    const formatted = new Intl.DateTimeFormat(locale, {
        day: 'numeric',
        month: 'long',
    }).format(date);

    if (currentKey === todayKey) return `${t('diary.today')}, ${formatted}`;
    if (currentKey === yesterdayKey) return `${t('diary.yesterday')}, ${formatted}`;
    if (currentKey === tomorrowKey) return `${t('diary.tomorrow')}, ${formatted}`;
    return formatted;
}

/** Checks if an amount is counted in portions (meals) and not in grams (ingredients). */
const isPortionUnit = (unit: string) => unit === 'portion';

/**
 * Loads the entries of a day from the daily balance. Without a dietetic profile the balance may be unavailable,
 * so the plain day schedule is used instead.
 *
 * @param key - the day in the `YYYY-MM-DD` format
 * @returns the entries of the day, or null when both requests fail
 */
async function fetchDayMeals(key: string): Promise<ScheduledMealResponse[] | null> {
    try {
        const res = await axiosClient.get<DailyBalanceResponse>('/analytics/daily-balance', {
            params: { date: key },
        });
        return res.data.meals ?? [];
    } catch {
        try {
            const res = await axiosClient.get<ScheduledMealResponse[]>('/schedule', {
                params: { from: key, to: key },
            });
            return res.data;
        } catch {
            return null;
        }
    }
}

/**
 * Food diary of a single day. It lists the eaten meals and ingredients by meal type and compares their totals
 * with the daily targets in a bar at the bottom of the page. Entries can be added, edited and removed, and
 * products used in new entries can be deducted from the pantry. A user without a dietetic profile sees a wizard
 * for creating one.
 */
export default function Diary() {
    const { t, i18n } = useTranslation();
    const locale = i18n.language.startsWith('pl') ? 'pl-PL' : 'en-US';
    const isEn = i18n.language.startsWith('en');

    /** Returns the translated name of a unit. */
    const unitLabel = (unit: string) => (isPortionUnit(unit) ? t('units.portion') : unit);

    const [selectedDate, setSelectedDate] = useState<Date>(() => new Date());
    /** All scheduled meals of the selected day, also those not eaten yet. */
    const [dayMeals, setDayMeals] = useState<ScheduledMealResponse[]>([]);
    const [actionError, setActionError] = useState('');
    /** Dietetic profile with the daily targets, or null when the user has none. */
    const [profile, setProfile] = useState<DietProfileSummary | null>(null);
    const [profileLoaded, setProfileLoaded] = useState(false);
    const [showOnboarding, setShowOnboarding] = useState(false);
    /** Tags and ingredients excluded by the user. */
    const [exclusions, setExclusions] = useState<UserExclusion[]>([]);

    /** Meal types whose lists are folded. */
    const [collapsedSections, setCollapsedSections] = useState<Partial<Record<MealType, boolean>>>({});
    /** Meal type for which the add window is open. */
    const [modalMealType, setModalMealType] = useState<MealType | null>(null);
    /** Entry whose amount is being edited. */
    const [editingAmount, setEditingAmount] = useState<EditingAmount | null>(null);
    /** Meal entry whose amount and ingredients are being edited. */
    const [editingMeal, setEditingMeal] = useState<EditingMeal | null>(null);
    /** Ids of the meal entries whose ingredient lists are unfolded. */
    const [expandedIds, setExpandedIds] = useState<string[]>([]);
    /** Loaded ingredient lists by entry id; null when loading failed. */
    const [ingredientCache, setIngredientCache] = useState<Record<string, ScheduledMealIngredients | null>>({});
    /** Current value of `expandedIds`, available to callbacks without recreating them. */
    const expandedRef = useRef<string[]>([]);

    /** Selected day in the `YYYY-MM-DD` format. */
    const dateKey = toDateKey(selectedDate);
    const isToday = dateKey === toDateKey(new Date());

    /** Loads the exclusions of the user. */
    const fetchExclusions = async () => {
        try {
            const response = await axiosClient.get<UserExclusion[]>('/exclusions');
            setExclusions(response.data);
        } catch {
            setExclusions([]);
        }
    };

    /** Loads the profile and the exclusions, and opens the profile wizard for a user without a profile. */
    useEffect(() => {
        const fetchUserContext = async () => {
            const maybeOpenOnboarding = () => {
                if (!isCurrentUserAdmin() && !isOnboardingSkippedForCurrentLogin()) {
                    setShowOnboarding(true);
                }
            };

            try {
                const response = await axiosClient.get<DietProfileSummary>('/profile/me');
                const data = response.data;

                if (data && data.targetCalories > 0) {
                    setProfile(data);
                } else {
                    setProfile(null);
                    maybeOpenOnboarding();
                }
            } catch (err) {
                setProfile(null);
                const status = axios.isAxiosError(err) ? err.response?.status : undefined;
                if (status && status !== 401 && status !== 403) {
                    maybeOpenOnboarding();
                }
            } finally {
                setProfileLoaded(true);
            }

            await fetchExclusions();
        };

        fetchUserContext();
    }, []);

    /** Loads the ingredients of a meal entry. */
    const loadIngredients = useCallback(async (id: string) => {
        try {
            const res = await axiosClient.get<ScheduledMealIngredients>(`/schedule/${id}/ingredients`);
            setIngredientCache((prev) => ({ ...prev, [id]: res.data }));
        } catch {
            setIngredientCache((prev) => ({ ...prev, [id]: null }));
        }
    }, []);

    /** Folds or unfolds the ingredient list of an entry and loads it when needed. */
    const toggleIngredients = (id: string) => {
        const next = expandedIds.includes(id) ? expandedIds.filter((x) => x !== id) : [...expandedIds, id];
        expandedRef.current = next;
        setExpandedIds(next);
        if (!expandedIds.includes(id) && !(id in ingredientCache)) {
            loadIngredients(id);
        }
    };

    /**
     * Shows the loaded entries of the day. Unfolded ingredient lists are loaded again, because an edit may have
     * changed them.
     */
    const applyDay = useCallback(
        (meals: ScheduledMealResponse[] | null) => {
            setDayMeals(meals ?? []);
            setActionError(meals ? '' : t('diary.loadError'));
            setIngredientCache({});
            const present = new Set((meals ?? []).map((m) => m.id));
            expandedRef.current = expandedRef.current.filter((id) => present.has(id));
            setExpandedIds(expandedRef.current);
            expandedRef.current.forEach((id) => loadIngredients(id));
        },
        [t, loadIngredients]
    );

    /** Loads and shows the given day. */
    const loadDay = useCallback(
        async (key: string) => applyDay(await fetchDayMeals(key)),
        [applyDay]
    );

    /** Loads the selected day; the result is ignored if the day changes in the meantime. */
    useEffect(() => {
        let cancelled = false;
        fetchDayMeals(dateKey).then((meals) => {
            if (!cancelled) applyDay(meals);
        });
        return () => {
            cancelled = true;
        };
    }, [dateKey, applyDay]);


    /** Eaten entries of the day, ready to be shown. */
    const entries = useMemo(
        () => dayMeals.filter(isScheduledMealEaten).map((item) => toDiaryRow(item, isEn)),
        [dayMeals, isEn]
    );

    /** Runs a change on the server, reloads the day and shows an error if the change failed. */
    const runAction = async (action: () => Promise<unknown>) => {
        let failed = false;
        try {
            await action();
        } catch {
            failed = true;
        }
        await loadDay(dateKey);
        if (failed) setActionError(t('diary.saveError'));
    };

    /** Meal types shown on the page: the preferred ones and those that already have entries. */
    const visibleMealTypes = useMemo(() => {
        if (profile?.preferredMealTypes && profile.preferredMealTypes.length > 0) {
            const used = new Set<MealType>(profile.preferredMealTypes);
            for (const e of entries) used.add(e.mealType);
            return ALL_MEAL_TYPES.filter((type) => used.has(type));
        }
        return ALL_MEAL_TYPES;
    }, [profile, entries]);

    /** Calories and macronutrients eaten during the day. */
    const totals = useMemo(() => {
        return entries.reduce(
            (acc, item) => ({
                calories: acc.calories + item.calories,
                protein: Math.round((acc.protein + item.protein) * 10) / 10,
                fat: Math.round((acc.fat + item.fat) * 10) / 10,
                carbs: Math.round((acc.carbs + item.carbs) * 10) / 10,
            }),
            { calories: 0, protein: 0, fat: 0, carbs: 0 }
        );
    }, [entries]);

    /** Uses the profile created in the wizard and loads the exclusions chosen there. */
    const handleOnboardingComplete = async (createdProfile: DietProfileSummary) => {
        sessionStorage.removeItem(ONBOARDING_SKIPPED_TOKEN_KEY);
        setProfile(createdProfile);
        setShowOnboarding(false);
        await fetchExclusions();
    };

    /** Closes the profile wizard until the next login. */
    const handleOnboardingSkip = () => {
        markOnboardingSkippedForCurrentLogin();
        setShowOnboarding(false);
    };

    /** Folds or unfolds a meal type. */
    const toggleSection = (mealType: MealType) => {
        setCollapsedSections((prev) => ({
            ...prev,
            [mealType]: !prev[mealType],
        }));
    };

    /** New entry waiting for the decision about taking its products out of the pantry. */
    const [pendingAdd, setPendingAdd] = useState<{
        payload: Record<string, unknown>;
        preview: PantryConsumptionPreview;
    } | null>(null);
    const [consumeBusy, setConsumeBusy] = useState(false);

    /** Saves a new entry. */
    const createDiaryEntry = (payload: Record<string, unknown>) =>
        axiosClient.post<ScheduledMealResponse>('/schedule', payload);

    /**
     * Adds an entry that is stored as eaten and never shown in the calendar. If its products are in the pantry,
     * the user is first asked which ones to deduct.
     */
    const handleAddEntry = async (entry: Omit<DiaryEntry, 'id'>) => {
        setModalMealType(null);
        setCollapsedSections((prev) => ({
            ...prev,
            [entry.mealType]: false,
        }));
        const payload = {
            mealId: entry.sourceType === 'MEAL' ? entry.sourceId : null,
            ingredientId: entry.sourceType === 'INGREDIENT' ? entry.sourceId : null,
            scheduledDate: dateKey,
            mealType: entry.mealType,
            servings: entry.quantity,
            addedInDiary: true,
            ingredients: entry.ingredients,
        };

        let preview: PantryConsumptionPreview | null = null;
        try {
            const res = await axiosClient.post<PantryConsumptionPreview>('/pantry/consumption/preview', {
                mealId: payload.mealId,
                ingredientId: payload.ingredientId,
                servings: payload.servings,
                ingredients: payload.ingredients,
            });
            preview = res.data;
        } catch {
            /** Without a preview the meal is moved without the pantry step. */
        }

        if (preview && hasPantryConsumption(preview)) {
            preview = {
                groups: preview.groups.map((group) => ({
                    ...group,
                    mealType: entry.mealType,
                    scheduledDate: dateKey,
                })),
            };
            setPendingAdd({ payload, preview });
            return;
        }
        await runAction(() => createDiaryEntry(payload));
    };

    /** Adds the waiting entry and leaves the pantry unchanged. */
    const handleConsumeSkip = async () => {
        if (!pendingAdd) return;
        const { payload } = pendingAdd;
        setPendingAdd(null);
        await runAction(() => createDiaryEntry(payload));
    };

    /** Adds the waiting entry and deducts the chosen products from the pantry. */
    const handleConsumeConfirm = async (skipped: PantryConsumeSkipped[]) => {
        if (!pendingAdd) return;
        const { payload } = pendingAdd;
        setConsumeBusy(true);
        await runAction(async () => {
            const res = await createDiaryEntry(payload);
            await axiosClient.post('/pantry/consumption', {
                scheduledMealIds: [res.data.id],
                skipped: skipped.map((s) => ({ ...s, scheduledMealId: res.data.id })),
            });
        });
        setConsumeBusy(false);
        setPendingAdd(null);
    };

    /**
     * Opens the editor of an entry: with ingredients for a meal, or only with the amount when they are not
     * available.
     */
    const startEdit = async (entry: DiaryRow) => {
        if (entry.mealId) {
            try {
                const res = await axiosClient.get<ScheduledMealIngredients>(`/schedule/${entry.id}/ingredients`);
                if (res.data.editable && res.data.ingredients.length > 0) {
                    setEditingMeal({ row: entry, data: res.data });
                    return;
                }
            } catch {
                /** Without the ingredients only the amount can be changed. */
            }
        }
        const options = await loadUnitOptions(entry);
        setEditingAmount({ row: entry, options });
    };

    /** Saves the new amount and ingredients of a meal entry. */
    const saveMealEdit = async (selection: MealEntrySelection) => {
        if (!editingMeal) return;
        const { row, data } = editingMeal;
        setEditingMeal(null);
        await runAction(() =>
            axiosClient.patch(`/schedule/${row.id}`, {
                servings: selection.servings,
                ...entryIngredientsPayload(selection.ingredients, data.ingredients, data.recipe),
            })
        );
    };

    /** Saves the new amount of an entry. Meals are stored in portions and ingredients in grams. */
    const saveEdit = async (selection: AmountSelection) => {
        if (!editingAmount || selection.baseQty <= 0) return;
        const entryId = editingAmount.row.id;
        const servings = editingAmount.row.mealId
            ? round2(selection.baseQty)
            : round1(selection.baseQty);
        setEditingAmount(null);
        await runAction(() => axiosClient.patch(`/schedule/${entryId}`, { servings }));
    };

    /**
     * Removes an entry from the diary. An entry planned in the calendar stays planned, and one added in the
     * diary is deleted. In both cases the backend returns the used products to the pantry.
     */
    const handleDelete = (entry: DiaryRow) =>
        runAction(() =>
            entry.addedInDiary
                ? axiosClient.delete(`/schedule/${entry.id}`)
                : axiosClient.patch(`/schedule/${entry.id}`, { isEaten: false })
        );

    /** Selects the day picked in the date field. */
    const handleDateInputChange = (value: string) => {
        if (!value) return;
        const [year, month, day] = value.split('-').map(Number);
        setSelectedDate(new Date(year, month - 1, day));
    };

    return (
        <div className="max-w-3xl mx-auto mt-4 pb-28 flex flex-col gap-4">
            <div className="bg-white rounded-2xl shadow-sm border border-gray-200 px-4 py-3 flex flex-wrap items-center justify-between gap-3">
                <div className="flex items-center gap-2">
                    <button
                        type="button"
                        onClick={() => setSelectedDate((d) => addDays(d, -1))}
                        className="w-9 h-9 rounded-xl border border-gray-200 hover:bg-gray-50 hover:border-gray-300 flex items-center justify-center text-gray-600 transition cursor-pointer"
                        aria-label={t('diary.prevDay')}
                    >
                        <svg
                            className="w-4 h-4"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth={2}
                            viewBox="0 0 24 24"
                        >
                            <path strokeLinecap="round" strokeLinejoin="round" d="M15 19l-7-7 7-7" />
                        </svg>
                    </button>

                    <span className="text-base sm:text-lg font-bold text-gray-800 min-w-44 text-center">
                        {formatDateHeading(selectedDate, locale, t)}
                    </span>

                    <button
                        type="button"
                        onClick={() => setSelectedDate((d) => addDays(d, 1))}
                        className="w-9 h-9 rounded-xl border border-gray-200 hover:bg-gray-50 hover:border-gray-300 flex items-center justify-center text-gray-600 transition cursor-pointer"
                        aria-label={t('diary.nextDay')}
                    >
                        <svg
                            className="w-4 h-4"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth={2}
                            viewBox="0 0 24 24"
                        >
                            <path strokeLinecap="round" strokeLinejoin="round" d="M9 5l7 7-7 7" />
                        </svg>
                    </button>
                </div>

                <div className="flex items-center gap-2">
                    {!isToday && (
                        <button
                            type="button"
                            onClick={() => setSelectedDate(new Date())}
                            className="px-3 py-1.5 rounded-xl text-sm font-semibold text-emerald-700 bg-emerald-50 hover:bg-emerald-100 transition cursor-pointer"
                        >
                            {t('diary.today')}
                        </button>
                    )}
                    <input
                        type="date"
                        value={dateKey}
                        onChange={(e) => handleDateInputChange(e.target.value)}
                        className="border border-gray-200 rounded-xl px-3 py-1.5 text-sm text-gray-700 focus:outline-none focus:border-emerald-500"
                    />
                </div>
            </div>

            {actionError && (
                <div className="bg-red-50 border border-red-200 text-red-700 text-sm px-4 py-3 rounded-xl">
                    {actionError}
                </div>
            )}

            <div className="flex flex-col gap-3">
                {visibleMealTypes.map((mealType) => {
                    const mealLabel = t(`mealTypes.${mealType}`);
                    const sectionEntries = entries.filter((e) => e.mealType === mealType);
                    const hasEntries = sectionEntries.length > 0;
                    const isCollapsed = Boolean(collapsedSections[mealType]);
                    const sectionTotals = sectionEntries.reduce(
                        (acc, e) => ({
                            calories: acc.calories + e.calories,
                            protein: Math.round((acc.protein + e.protein) * 10) / 10,
                            fat: Math.round((acc.fat + e.fat) * 10) / 10,
                            carbs: Math.round((acc.carbs + e.carbs) * 10) / 10,
                        }),
                        { calories: 0, protein: 0, fat: 0, carbs: 0 }
                    );

                    return (
                        <section
                            key={mealType}
                            className="bg-white rounded-2xl shadow-sm border border-gray-200 overflow-hidden"
                        >
                            <div
                                onClick={() => {
                                    if (hasEntries) toggleSection(mealType);
                                }}
                                className={`px-5 py-4 grid grid-cols-[1fr_auto] sm:grid-cols-[1fr_auto_1fr] items-center gap-3 select-none transition ${
                                    hasEntries ? 'cursor-pointer hover:bg-gray-50/70' : ''
                                }`}
                            >
                                <div className="min-w-0">
                                    <h2 className="text-base font-bold text-gray-800 truncate">
                                        {mealLabel}
                                    </h2>
                                    <div className="flex sm:hidden items-center gap-2 text-xs text-gray-500 mt-0.5">
                                        <span className="font-bold text-emerald-700">
                                            {sectionTotals.calories} kcal
                                        </span>
                                        <span>·</span>
                                        <span>{t('macros.proteinShort')} {Math.round(sectionTotals.protein)}g</span>
                                        <span>{t('macros.fatShort')} {Math.round(sectionTotals.fat)}g</span>
                                        <span>{t('macros.carbsShort')} {Math.round(sectionTotals.carbs)}g</span>
                                    </div>
                                </div>

                                <div className="hidden sm:flex items-center gap-4 text-xs text-gray-500">
                                    <span className="text-sm font-bold text-emerald-700">
                                        {sectionTotals.calories} kcal
                                    </span>
                                    <div className="flex items-center gap-3">
                                        <span>
                                            {t('macros.proteinShort')}{' '}
                                            <strong className="text-gray-700 font-semibold">
                                                {Math.round(sectionTotals.protein)}g
                                            </strong>
                                        </span>
                                        <span>
                                            {t('macros.fatShort')}{' '}
                                            <strong className="text-gray-700 font-semibold">
                                                {Math.round(sectionTotals.fat)}g
                                            </strong>
                                        </span>
                                        <span>
                                            {t('macros.carbsShort')}{' '}
                                            <strong className="text-gray-700 font-semibold">
                                                {Math.round(sectionTotals.carbs)}g
                                            </strong>
                                        </span>
                                    </div>
                                </div>

                                <div className="flex justify-end">
                                    <button
                                        type="button"
                                        onClick={(e) => {
                                            e.stopPropagation();
                                            setModalMealType(mealType);
                                        }}
                                        className="w-9 h-9 rounded-full bg-emerald-50 text-emerald-700 hover:bg-emerald-600 hover:text-white transition flex items-center justify-center cursor-pointer"
                                        aria-label={t('addEntry.title', { meal: mealLabel })}
                                        title={t('addEntry.title', { meal: mealLabel })}
                                    >
                                        <svg
                                            className="w-5 h-5"
                                            fill="none"
                                            stroke="currentColor"
                                            strokeWidth={2.2}
                                            viewBox="0 0 24 24"
                                        >
                                            <path strokeLinecap="round" strokeLinejoin="round" d="M12 5v14M5 12h14" />
                                        </svg>
                                    </button>
                                </div>
                            </div>

                            {hasEntries && !isCollapsed && (
                                <div className="border-t border-gray-100 divide-y divide-gray-100 px-5">
                                    {sectionEntries.map((entry) => {
                                        const isExpanded = expandedIds.includes(entry.id);
                                        const details = ingredientCache[entry.id];
                                        const texts = (
                                            <div className="min-w-0">
                                                <div className="text-sm font-medium text-gray-800 truncate">
                                                    {entry.name}
                                                </div>
                                                <div className="text-xs text-gray-500 mt-0.5">
                                                    {entry.quantity} {unitLabel(entry.unit)} ·{' '}
                                                    {entry.ingredientsChanged && (
                                                        <>
                                                            <span className="text-emerald-700">
                                                                {t('entryIngredients.changed')}
                                                            </span>{' '}
                                                            ·{' '}
                                                        </>
                                                    )}
                                                    {t('macros.proteinShort')} {entry.protein}g ·{' '}
                                                    {t('macros.fatShort')} {entry.fat}g · {t('macros.carbsShort')} {entry.carbs}g
                                                </div>
                                            </div>
                                        );
                                        return (
                                            <div key={entry.id} className="py-3">
                                                <div className="flex items-center justify-between gap-3">
                                                    {entry.mealId ? (
                                                        <button
                                                            type="button"
                                                            onClick={() => toggleIngredients(entry.id)}
                                                            aria-expanded={isExpanded}
                                                            title={t(isExpanded ? 'entryIngredients.hide' : 'entryIngredients.show')}
                                                            className="min-w-0 flex items-start gap-2 text-left cursor-pointer group"
                                                        >
                                                            <svg
                                                                className={`w-4 h-4 mt-0.5 shrink-0 text-gray-400 group-hover:text-emerald-700 transition-transform ${
                                                                    isExpanded ? 'rotate-90' : ''
                                                                }`}
                                                                fill="none"
                                                                stroke="currentColor"
                                                                strokeWidth={2}
                                                                viewBox="0 0 24 24"
                                                            >
                                                                <path strokeLinecap="round" strokeLinejoin="round" d="M9 5l7 7-7 7" />
                                                            </svg>
                                                            {texts}
                                                        </button>
                                                    ) : (
                                                        <div className="min-w-0 flex items-start gap-2">
                                                            <span className="w-4 shrink-0" />
                                                            {texts}
                                                        </div>
                                                    )}

                                                    <div className="flex items-center gap-2 shrink-0">
                                                        <span className="text-sm font-semibold text-gray-700 mr-1">
                                                            {entry.calories} kcal
                                                        </span>
                                                        <button
                                                            type="button"
                                                            onClick={() => startEdit(entry)}
                                                            className="p-1.5 rounded-lg text-gray-400 hover:text-emerald-600 hover:bg-emerald-50 transition cursor-pointer"
                                                            title={t('diary.editQuantity')}
                                                            aria-label={t('diary.editQuantity')}
                                                        >
                                                            <svg
                                                                className="w-4 h-4"
                                                                fill="none"
                                                                stroke="currentColor"
                                                                strokeWidth={1.8}
                                                                viewBox="0 0 24 24"
                                                            >
                                                                <path
                                                                    strokeLinecap="round"
                                                                    strokeLinejoin="round"
                                                                    d="M16.862 4.487a2.1 2.1 0 1 1 2.97 2.97L8.25 19.04 4 20l.96-4.25L16.862 4.487Z"
                                                                />
                                                            </svg>
                                                        </button>
                                                        <button
                                                            type="button"
                                                            onClick={() => handleDelete(entry)}
                                                            className="p-1.5 rounded-lg text-gray-400 hover:text-red-600 hover:bg-red-50 transition cursor-pointer"
                                                            title={t('diary.deleteEntry')}
                                                            aria-label={t('diary.deleteEntry')}
                                                        >
                                                            <svg
                                                                className="w-4 h-4"
                                                                fill="none"
                                                                stroke="currentColor"
                                                                strokeWidth={1.8}
                                                                viewBox="0 0 24 24"
                                                            >
                                                                <path
                                                                    strokeLinecap="round"
                                                                    strokeLinejoin="round"
                                                                    d="M4 7h16M10 11v6M14 11v6M6 7l1 12a2 2 0 0 0 2 2h6a2 2 0 0 0 2-2l1-12M9 7V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v3"
                                                                />
                                                            </svg>
                                                        </button>
                                                    </div>
                                                </div>

                                                {isExpanded && (
                                                    <div className="mt-2 ml-6 bg-gray-50 border border-gray-100 rounded-lg px-3 py-2">
                                                        {details === undefined ? (
                                                            <p className="text-xs text-gray-500">{t('common.loading')}</p>
                                                        ) : details === null ? (
                                                            <p className="text-xs text-red-600">{t('entryIngredients.loadError')}</p>
                                                        ) : (
                                                            <div className="grid grid-cols-1 sm:grid-cols-2 gap-x-6 gap-y-1">
                                                                {details.ingredients.map((item) => {
                                                                    const total = item.gramsPerServing * entry.quantity;
                                                                    const pieces = approxPieces(total, item.pieceWeightG);
                                                                    return (
                                                                        <div
                                                                            key={item.ingredientId}
                                                                            className="flex items-center justify-between gap-2 text-xs"
                                                                        >
                                                                            <span className="text-gray-700 min-w-0">
                                                                                {localizedName(item.name, item.nameEn, isEn)}
                                                                            </span>
                                                                            <span className="whitespace-nowrap">
                                                                                <span className="font-semibold text-gray-800">
                                                                                    {formatGrams(total)} {t('units.g')}
                                                                                </span>
                                                                                {pieces !== null && (
                                                                                    <span className="text-gray-500 ml-1">
                                                                                        ≈ {formatHalves(pieces)}{' '}
                                                                                        {t('ingredients.unitPiece')}
                                                                                    </span>
                                                                                )}
                                                                            </span>
                                                                        </div>
                                                                    );
                                                                })}
                                                            </div>
                                                        )}
                                                    </div>
                                                )}
                                            </div>
                                        );
                                    })}
                                </div>
                            )}
                        </section>
                    );
                })}
            </div>

            {profileLoaded && (
                <div className="fixed bottom-0 inset-x-0 z-30 bg-white border-t border-gray-200 shadow-lg">
                    <div className="max-w-3xl mx-auto px-5 py-3.5">
                        {profile && profile.targetCalories > 0 ? (
                            <div className="grid grid-cols-2 sm:grid-cols-4 gap-4">
                                <NutritionProgressBar
                                    label={t('diary.calories')}
                                    value={totals.calories}
                                    target={profile.targetCalories}
                                    unit="kcal"
                                    barClassName="bg-emerald-600"
                                />
                                <NutritionProgressBar
                                    label={t('diary.protein')}
                                    value={totals.protein}
                                    target={profile.targetProteinG}
                                    unit="g"
                                    barClassName="bg-protein-500"
                                />
                                <NutritionProgressBar
                                    label={t('diary.fat')}
                                    value={totals.fat}
                                    target={profile.targetFatsG}
                                    unit="g"
                                    barClassName="bg-fat-500"
                                />
                                <NutritionProgressBar
                                    label={t('diary.carbs')}
                                    value={totals.carbs}
                                    target={profile.targetCarbsG}
                                    unit="g"
                                    barClassName="bg-carbs-500"
                                />
                            </div>
                        ) : (
                            <div className="flex flex-wrap items-center justify-between gap-3 py-1">
                                <div>
                                    <p className="font-bold text-gray-800 text-sm">
                                        {t('diary.completeProfileTitle')}
                                    </p>
                                    <p className="text-xs text-gray-500">
                                        {t('diary.eatenToday')} {totals.calories} kcal ({t('macros.proteinShort')}{' '}
                                        {Math.round(totals.protein)}g · {t('macros.fatShort')} {Math.round(totals.fat)}g ·{' '}
                                        {t('macros.carbsShort')} {Math.round(totals.carbs)}g)
                                    </p>
                                </div>
                                <Link
                                    to="/profile/diet"
                                    className="bg-emerald-600 text-white text-sm font-bold px-4 py-2 rounded-xl hover:bg-emerald-700 transition"
                                >
                                    {t('diary.completeProfile')}
                                </Link>
                            </div>
                        )}
                    </div>
                </div>
            )}

            {showOnboarding && (
                <ProfileOnboardingModal
                    onComplete={handleOnboardingComplete}
                    onSkip={handleOnboardingSkip}
                />
            )}

            {modalMealType && (
                <AddEntryModal
                    mealType={modalMealType}
                    mealLabel={t(`mealTypes.${modalMealType}`)}
                    exclusions={exclusions}
                    onClose={() => setModalMealType(null)}
                    onAdd={handleAddEntry}
                />
            )}

            {pendingAdd && (
                <PantryConsumeModal
                    preview={pendingAdd.preview}
                    busy={consumeBusy}
                    onCancel={() => setPendingAdd(null)}
                    onSkip={handleConsumeSkip}
                    onConfirm={handleConsumeConfirm}
                />
            )}

            {editingMeal && (
                <MealEntryModal
                    key={editingMeal.row.id}
                    title={editingMeal.row.name}
                    subtitle={t(`mealTypes.${editingMeal.row.mealType}`)}
                    data={editingMeal.data}
                    initialServings={editingMeal.row.quantity}
                    confirmLabel={t('common.save')}
                    onConfirm={saveMealEdit}
                    onClose={() => setEditingMeal(null)}
                />
            )}

            {editingAmount && (
                <AmountPickerModal
                    key={editingAmount.row.id}
                    title={editingAmount.row.name}
                    subtitle={t(`mealTypes.${editingAmount.row.mealType}`)}
                    options={editingAmount.options}
                    nutritionPerBase={editingAmount.row.perBase}
                    initialUnit={bestUnitFor(editingAmount.row.quantity, editingAmount.options).unit}
                    initialAmount={bestUnitFor(editingAmount.row.quantity, editingAmount.options).amount}
                    confirmLabel={t('common.save')}
                    onConfirm={saveEdit}
                    onClose={() => setEditingAmount(null)}
                />
            )}
        </div>
    );
}
