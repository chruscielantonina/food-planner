import { useState, useEffect, useMemo, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import axios from 'axios';
import type { TFunction } from 'i18next';
import axiosClient from '../api/axiosClient';
import AddEntryModal from './AddEntryModal';
import ProfileOnboardingModal from './ProfileOnboardingModal';
import type {
    DiaryEntry,
    DietProfileSummary,
    MealType,
    UserExclusion,
} from '../types/diary';
import {
    isScheduledMealEaten,
    type DailyBalanceResponse,
    type ScheduledMealResponse,
} from '../types/calendar';

/**
 * A diary entry is a scheduled meal that was moved to the diary (isEaten = true).
 * The diary and the calendar share the same data in the database.
 */
interface DiaryRow {
    id: string;
    mealType: MealType;
    name: string;
    quantity: number;
    unit: string;
    calories: number;
    protein: number;
    fat: number;
    carbs: number;
}

function round1(val: number): number {
    return Math.round(val * 10) / 10;
}

function toDiaryRow(item: ScheduledMealResponse): DiaryRow {
    return {
        id: item.id,
        mealType: item.mealType,
        name: item.name,
        quantity: round1(item.servings),
        unit: item.mealId ? 'portion' : item.unit || 'g',
        calories: Math.round(item.calories),
        protein: round1(item.protein),
        fat: round1(item.fats),
        carbs: round1(item.carbs),
    };
}

const ALL_MEAL_TYPES: MealType[] = [
    'BREAKFAST',
    'SECOND_BREAKFAST',
    'LUNCH',
    'SNACK',
    'DINNER',
];

const ONBOARDING_SKIPPED_TOKEN_KEY = 'diet_onboarding_skipped_token';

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

function isOnboardingSkippedForCurrentLogin(): boolean {
    const currentToken = localStorage.getItem('jwt_token');
    if (!currentToken) return false;
    return sessionStorage.getItem(ONBOARDING_SKIPPED_TOKEN_KEY) === currentToken;
}

function markOnboardingSkippedForCurrentLogin(): void {
    const currentToken = localStorage.getItem('jwt_token');
    if (currentToken) {
        sessionStorage.setItem(ONBOARDING_SKIPPED_TOKEN_KEY, currentToken);
    }
}

function toDateKey(date: Date): string {
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, '0');
    const day = String(date.getDate()).padStart(2, '0');
    return `${year}-${month}-${day}`;
}

function addDays(date: Date, delta: number): Date {
    const next = new Date(date);
    next.setDate(next.getDate() + delta);
    return next;
}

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

// The backend returns the unit 'porcja' for meals, the frontend uses 'portion'
const isPortionUnit = (unit: string) => unit === 'porcja' || unit === 'portion';

/**
 * Loads the day's entries from the daily balance (UC-6.1). Without a dietetic profile the balance
 * may be unavailable, so the plain day schedule is used instead. Returns null when both calls fail.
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

export default function Diary() {
    const { t, i18n } = useTranslation();
    const locale = i18n.language.startsWith('pl') ? 'pl-PL' : 'en-US';

    const unitLabel = (unit: string) => (isPortionUnit(unit) ? t('units.portion') : unit);

    const [selectedDate, setSelectedDate] = useState<Date>(() => new Date());
    const [dayMeals, setDayMeals] = useState<ScheduledMealResponse[]>([]);
    const [loadedDateKey, setLoadedDateKey] = useState<string | null>(null);
    const [actionError, setActionError] = useState('');
    const [profile, setProfile] = useState<DietProfileSummary | null>(null);
    const [profileLoaded, setProfileLoaded] = useState(false);
    const [showOnboarding, setShowOnboarding] = useState(false);
    const [exclusions, setExclusions] = useState<UserExclusion[]>([]);

    const [collapsedSections, setCollapsedSections] = useState<Partial<Record<MealType, boolean>>>({});
    const [modalMealType, setModalMealType] = useState<MealType | null>(null);
    const [editingEntryId, setEditingEntryId] = useState<string | null>(null);
    const [editingQuantity, setEditingQuantity] = useState('');

    const dateKey = toDateKey(selectedDate);
    const isToday = dateKey === toDateKey(new Date());

    const fetchExclusions = async () => {
        try {
            const response = await axiosClient.get<UserExclusion[]>('/exclusions');
            setExclusions(response.data);
        } catch {
            setExclusions([]);
        }
    };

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

    const applyDay = useCallback(
        (key: string, meals: ScheduledMealResponse[] | null) => {
            setDayMeals(meals ?? []);
            setActionError(meals ? '' : t('diary.loadError'));
            setLoadedDateKey(key);
        },
        [t]
    );

    const loadDay = useCallback(
        async (key: string) => applyDay(key, await fetchDayMeals(key)),
        [applyDay]
    );

    useEffect(() => {
        let cancelled = false;
        fetchDayMeals(dateKey).then((meals) => {
            if (!cancelled) applyDay(dateKey, meals);
        });
        return () => {
            cancelled = true;
        };
    }, [dateKey, applyDay]);

    const entriesLoading = loadedDateKey !== dateKey;

    const entries = useMemo(
        () => dayMeals.filter(isScheduledMealEaten).map(toDiaryRow),
        [dayMeals]
    );
    const plannedNotEaten = useMemo(
        () => dayMeals.filter((m) => !isScheduledMealEaten(m)),
        [dayMeals]
    );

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

    const visibleMealTypes = useMemo(() => {
        if (profile?.preferredMealTypes && profile.preferredMealTypes.length > 0) {
            const used = new Set<MealType>(profile.preferredMealTypes);
            for (const m of dayMeals) used.add(m.mealType);
            return ALL_MEAL_TYPES.filter((type) => used.has(type));
        }
        return ALL_MEAL_TYPES;
    }, [profile, dayMeals]);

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

    const handleOnboardingComplete = async (createdProfile: DietProfileSummary) => {
        sessionStorage.removeItem(ONBOARDING_SKIPPED_TOKEN_KEY);
        setProfile(createdProfile);
        setShowOnboarding(false);
        await fetchExclusions();
    };

    const handleOnboardingSkip = () => {
        markOnboardingSkippedForCurrentLogin();
        setShowOnboarding(false);
    };

    const toggleSection = (mealType: MealType) => {
        setCollapsedSections((prev) => ({
            ...prev,
            [mealType]: !prev[mealType],
        }));
    };

    // Adding from the diary creates a schedule entry that is already moved to the diary
    const handleAddEntry = async (entry: Omit<DiaryEntry, 'id'>) => {
        setModalMealType(null);
        setCollapsedSections((prev) => ({
            ...prev,
            [entry.mealType]: false,
        }));
        await runAction(async () => {
            const created = await axiosClient.post<ScheduledMealResponse>('/schedule', {
                mealId: entry.sourceType === 'MEAL' ? entry.sourceId : null,
                ingredientId: entry.sourceType === 'INGREDIENT' ? entry.sourceId : null,
                scheduledDate: dateKey,
                mealType: entry.mealType,
                servings: entry.quantity,
            });
            await axiosClient.patch(`/schedule/${created.data.id}`, { isEaten: true });
        });
    };

    const startEdit = (entry: DiaryRow) => {
        setEditingEntryId(entry.id);
        setEditingQuantity(String(entry.quantity));
    };

    const saveEdit = async (entryId: string) => {
        const qty = parseFloat(editingQuantity);
        if (Number.isNaN(qty) || qty <= 0) return;
        setEditingEntryId(null);
        await runAction(() => axiosClient.patch(`/schedule/${entryId}`, { servings: qty }));
    };

    const handleDelete = (entryId: string) =>
        runAction(() => axiosClient.delete(`/schedule/${entryId}`));

    const handleSetEaten = (entryId: string, eaten: boolean) =>
        runAction(() => axiosClient.patch(`/schedule/${entryId}`, { isEaten: eaten }));

    const handleDateInputChange = (value: string) => {
        if (!value) return;
        const [year, month, day] = value.split('-').map(Number);
        setSelectedDate(new Date(year, month - 1, day));
    };

    const progressPercent = (consumed: number, target: number) => {
        if (!target || target <= 0) return 0;
        return Math.min(100, Math.round((consumed / target) * 100));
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

            {!entriesLoading && entries.length === 0 && plannedNotEaten.length > 0 && (
                <div className="bg-amber-50 border border-amber-200 text-amber-900 text-sm px-4 py-3 rounded-xl flex flex-wrap items-center justify-between gap-2">
                    <span>{t('diary.plannedHint', { count: plannedNotEaten.length })}</span>
                    <button
                        type="button"
                        onClick={() =>
                            runAction(() =>
                                Promise.all(
                                    plannedNotEaten.map((m) =>
                                        axiosClient.patch(`/schedule/${m.id}`, { isEaten: true })
                                    )
                                )
                            )
                        }
                        className="px-3 py-1.5 rounded-lg text-xs font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer"
                    >
                        → {t('diary.markAllPlanned')}
                    </button>
                </div>
            )}

            <div className="flex flex-col gap-3">
                {visibleMealTypes.map((mealType) => {
                    const mealLabel = t(`mealTypes.${mealType}`);
                    const sectionEntries = entries.filter((e) => e.mealType === mealType);
                    const sectionPlanned = plannedNotEaten.filter((m) => m.mealType === mealType);
                    const hasEntries = sectionEntries.length > 0 || sectionPlanned.length > 0;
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
                                    {sectionEntries.map((entry) => (
                                        <div
                                            key={entry.id}
                                            className="flex items-center justify-between gap-3 py-3"
                                        >
                                            <div className="min-w-0">
                                                <div className="text-sm font-medium text-gray-800 truncate">
                                                    {entry.name}
                                                </div>
                                                {editingEntryId === entry.id ? (
                                                    <div className="flex flex-wrap items-center gap-2 mt-1.5">
                                                        <input
                                                            type="number"
                                                            step="any"
                                                            min="0.01"
                                                            value={editingQuantity}
                                                            onChange={(e) => setEditingQuantity(e.target.value)}
                                                            className="w-24 border border-gray-300 rounded-lg px-2 py-1 text-xs focus:outline-none focus:border-emerald-500"
                                                        />
                                                        <span className="text-xs text-gray-500">{unitLabel(entry.unit)}</span>
                                                        <button
                                                            type="button"
                                                            onClick={() => saveEdit(entry.id)}
                                                            className="text-xs bg-emerald-600 text-white font-semibold px-2.5 py-1 rounded-lg hover:bg-emerald-700 cursor-pointer"
                                                        >
                                                            {t('common.save')}
                                                        </button>
                                                        <button
                                                            type="button"
                                                            onClick={() => setEditingEntryId(null)}
                                                            className="text-xs bg-gray-100 text-gray-700 font-medium px-2.5 py-1 rounded-lg hover:bg-gray-200 cursor-pointer"
                                                        >
                                                            {t('common.cancel')}
                                                        </button>
                                                    </div>
                                                ) : (
                                                    <div className="text-xs text-gray-500 mt-0.5">
                                                        {entry.quantity} {unitLabel(entry.unit)} · {t('macros.proteinShort')} {entry.protein}g ·{' '}
                                                        {t('macros.fatShort')} {entry.fat}g · {t('macros.carbsShort')} {entry.carbs}g
                                                    </div>
                                                )}
                                            </div>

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
                                                    onClick={() => handleSetEaten(entry.id, false)}
                                                    className="p-1.5 rounded-lg text-gray-400 hover:text-amber-600 hover:bg-amber-50 transition cursor-pointer text-sm leading-none"
                                                    title={t('diary.backToPlanned')}
                                                    aria-label={t('diary.backToPlanned')}
                                                >
                                                    ↺
                                                </button>
                                                <button
                                                    type="button"
                                                    onClick={() => handleDelete(entry.id)}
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
                                    ))}

                                    {/* Planned in the calendar, not moved to the diary yet */}
                                    {sectionPlanned.map((item) => (
                                        <div
                                            key={item.id}
                                            className="flex items-center justify-between gap-3 py-3 opacity-70"
                                        >
                                            <div className="min-w-0">
                                                <div className="text-sm font-medium text-gray-700 truncate">
                                                    {item.name}
                                                </div>
                                                <div className="text-xs text-gray-500 mt-0.5">
                                                    {t('diary.plannedBadge')} · {round1(item.servings)}{' '}
                                                    {unitLabel(item.mealId ? 'portion' : item.unit || 'g')} ·{' '}
                                                    {Math.round(item.calories)} kcal
                                                </div>
                                            </div>
                                            <button
                                                type="button"
                                                onClick={() => handleSetEaten(item.id, true)}
                                                className="shrink-0 text-xs px-2.5 py-1 rounded-lg bg-emerald-50 text-emerald-700 font-semibold hover:bg-emerald-600 hover:text-white transition cursor-pointer"
                                            >
                                                → {t('calendar.eaten.mark')}
                                            </button>
                                        </div>
                                    ))}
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
                                <div>
                                    <div className="flex justify-between text-xs text-gray-600 mb-1.5">
                                        <span className="font-semibold text-gray-800">{t('diary.calories')}</span>
                                        <span
                                            className={
                                                totals.calories > profile.targetCalories
                                                    ? 'text-red-600 font-semibold'
                                                    : ''
                                            }
                                        >
                                            {totals.calories}/{Math.round(profile.targetCalories)} kcal
                                        </span>
                                    </div>
                                    <div className="w-full h-1.5 bg-gray-200 rounded-full overflow-hidden">
                                        <div
                                            className={`h-full transition-all ${
                                                totals.calories > profile.targetCalories ? 'bg-red-500' : 'bg-emerald-600'
                                            }`}
                                            style={{
                                                width: `${progressPercent(totals.calories, profile.targetCalories)}%`,
                                            }}
                                        />
                                    </div>
                                </div>

                                <div>
                                    <div className="flex justify-between text-xs text-gray-600 mb-1.5">
                                        <span className="font-semibold text-gray-800">{t('diary.protein')}</span>
                                        <span>
                                            {Math.round(totals.protein)}/{Math.round(profile.targetProteinG)}g
                                        </span>
                                    </div>
                                    <div className="w-full h-1.5 bg-gray-200 rounded-full overflow-hidden">
                                        <div
                                            className="h-full bg-blue-500 transition-all"
                                            style={{
                                                width: `${progressPercent(totals.protein, profile.targetProteinG)}%`,
                                            }}
                                        />
                                    </div>
                                </div>

                                <div>
                                    <div className="flex justify-between text-xs text-gray-600 mb-1.5">
                                        <span className="font-semibold text-gray-800">{t('diary.fat')}</span>
                                        <span>
                                            {Math.round(totals.fat)}/{Math.round(profile.targetFatsG)}g
                                        </span>
                                    </div>
                                    <div className="w-full h-1.5 bg-gray-200 rounded-full overflow-hidden">
                                        <div
                                            className="h-full bg-amber-500 transition-all"
                                            style={{
                                                width: `${progressPercent(totals.fat, profile.targetFatsG)}%`,
                                            }}
                                        />
                                    </div>
                                </div>

                                <div>
                                    <div className="flex justify-between text-xs text-gray-600 mb-1.5">
                                        <span className="font-semibold text-gray-800">{t('diary.carbs')}</span>
                                        <span>
                                            {Math.round(totals.carbs)}/{Math.round(profile.targetCarbsG)}g
                                        </span>
                                    </div>
                                    <div className="w-full h-1.5 bg-gray-200 rounded-full overflow-hidden">
                                        <div
                                            className="h-full bg-violet-500 transition-all"
                                            style={{
                                                width: `${progressPercent(totals.carbs, profile.targetCarbsG)}%`,
                                            }}
                                        />
                                    </div>
                                </div>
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
        </div>
    );
}
