import { useState, useEffect, useMemo, useCallback } from 'react';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import { addDiaryEntry } from '../api/diaryStub';
import type { DietProfileSummary, MealType } from '../types/diary';
import {
    isScheduledMealEaten,
    isScheduledMealPrepDay,
    type ApplyMealPlanRequest,
    type GeneratedDayPlanResponse,
    type GeneratedMealSlotResponse,
    type GeneratedPlanResponse,
    type MealPrepBatchResponse,
    type ScheduledMealResponse,
} from '../types/calendar';
import GeneratePlanModal, { type GenerationOptionsSnapshot } from './GeneratePlanModal';
import ScheduleSlotModal, { type SlotModalMode } from './ScheduleSlotModal';
import MealPrepModal from './MealPrepModal';

const ALL_MEAL_TYPES: MealType[] = [
    'BREAKFAST',
    'SECOND_BREAKFAST',
    'LUNCH',
    'SNACK',
    'DINNER',
];

type ViewMode = 'week' | 'day';

interface SlotModalState {
    date: string;
    mealType: MealType;
    initialTab: SlotModalMode;
    editingScheduled?: ScheduledMealResponse | null;
    replaceScheduledMealId?: string | null;
    draftSlot?: GeneratedMealSlotResponse | null;
}

function toDateKey(date: Date): string {
    const y = date.getFullYear();
    const m = String(date.getMonth() + 1).padStart(2, '0');
    const d = String(date.getDate()).padStart(2, '0');
    return `${y}-${m}-${d}`;
}

function parseDateKey(dateKey: string): Date {
    const [y, m, d] = dateKey.split('-').map(Number);
    return new Date(y, m - 1, d);
}

function addDays(date: Date, delta: number): Date {
    const next = new Date(date);
    next.setDate(next.getDate() + delta);
    return next;
}

function getStartOfWeek(date: Date): Date {
    const d = new Date(date.getFullYear(), date.getMonth(), date.getDate());
    const day = d.getDay();
    const diff = day === 0 ? -6 : 1 - day;
    d.setDate(d.getDate() + diff);
    return d;
}

function round1(val: number): number {
    return Math.round(val * 10) / 10;
}

function progressPercent(value: number, target: number): number {
    if (!target || target <= 0) return 0;
    return Math.min(100, Math.round((value / target) * 100));
}

export default function Calendar() {
    const { t, i18n } = useTranslation();
    const locale = i18n.language.startsWith('pl') ? 'pl-PL' : 'en-US';

    const [viewMode, setViewMode] = useState<ViewMode>('week');
    const [selectedDate, setSelectedDate] = useState<Date>(() => new Date());

    const [profile, setProfile] = useState<DietProfileSummary | null>(null);
    const [scheduledMeals, setScheduledMeals] = useState<ScheduledMealResponse[]>([]);
    const [activeBatches, setActiveBatches] = useState<MealPrepBatchResponse[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [successMsg, setSuccessMsg] = useState('');

    // Podgląd wygenerowanego planu (zatwierdzany dzień po dniu lub zbiorczo)
    const [draftDays, setDraftDays] = useState<Record<string, GeneratedDayPlanResponse>>({});
    const [draftWarnings, setDraftWarnings] = useState<string[]>([]);
    const [lastGenOptions, setLastGenOptions] = useState<GenerationOptionsSnapshot | null>(null);
    const [approvingDate, setApprovingDate] = useState<string | null>(null);
    const [rerollingDate, setRerollingDate] = useState<string | null>(null);

    // Modale
    const [showGenerateModal, setShowGenerateModal] = useState(false);
    const [showMealPrepModal, setShowMealPrepModal] = useState(false);
    const [slotModal, setSlotModal] = useState<SlotModalState | null>(null);

    const todayKey = toDateKey(new Date());

    const visibleDates = useMemo(() => {
        if (viewMode === 'day') {
            return [selectedDate];
        }
        const monday = getStartOfWeek(selectedDate);
        return Array.from({ length: 7 }, (_, i) => addDays(monday, i));
    }, [viewMode, selectedDate]);

    const rangeFrom = toDateKey(visibleDates[0]);
    const rangeTo = toDateKey(visibleDates[visibleDates.length - 1]);

    const visibleMealTypes = useMemo(() => {
        const base =
            profile?.preferredMealTypes && profile.preferredMealTypes.length > 0
                ? profile.preferredMealTypes
                : ALL_MEAL_TYPES;

        const usedTypes = new Set<MealType>(base);
        for (const item of scheduledMeals) {
            usedTypes.add(item.mealType);
        }
        for (const day of Object.values(draftDays)) {
            for (const slot of day.meals) {
                usedTypes.add(slot.mealType);
            }
        }
        return ALL_MEAL_TYPES.filter((mt) => usedTypes.has(mt));
    }, [profile, scheduledMeals, draftDays]);

    const fetchProfile = useCallback(async () => {
        try {
            const res = await axiosClient.get<DietProfileSummary>('/profile/me');
            setProfile(res.data?.targetCalories > 0 ? res.data : null);
        } catch {
            setProfile(null);
        }
    }, []);

    const fetchSchedule = useCallback(async () => {
        setLoading(true);
        setError('');
        try {
            const [schedRes, batchRes] = await Promise.allSettled([
                axiosClient.get<ScheduledMealResponse[]>('/schedule', {
                    params: { from: rangeFrom, to: rangeTo },
                }),
                axiosClient.get<MealPrepBatchResponse[]>('/meal-prep/active'),
            ]);

            if (schedRes.status === 'fulfilled') {
                setScheduledMeals(schedRes.value.data);
            } else {
                setError(t('calendar.loadError'));
            }
            if (batchRes.status === 'fulfilled') {
                setActiveBatches(batchRes.value.data);
            }
        } finally {
            setLoading(false);
        }
    }, [rangeFrom, rangeTo, t]);

    useEffect(() => {
        fetchProfile();
    }, [fetchProfile]);

    useEffect(() => {
        fetchSchedule();
    }, [fetchSchedule]);

    const scheduleByDateAndType = useMemo(() => {
        const map: Record<string, ScheduledMealResponse[]> = {};
        for (const item of scheduledMeals) {
            const key = `${item.scheduledDate}__${item.mealType}`;
            if (!map[key]) map[key] = [];
            map[key].push(item);
        }
        return map;
    }, [scheduledMeals]);

    const draftDayCount = Object.keys(draftDays).length;

    // --- Obsługa wygenerowanego podglądu (UC-5.2, UC-5.3, UC-5.8) ---
    const handlePlanGenerated = async (
        plan: GeneratedPlanResponse,
        options: GenerationOptionsSnapshot
    ) => {
        setShowGenerateModal(false);
        setError('');
        setSuccessMsg('');
        setLastGenOptions(options);
        setDraftWarnings(plan.warnings ?? []);

        let occupiedKeys = new Set<string>();
        if (!options.overwriteExisting) {
            try {
                const existingRes = await axiosClient.get<ScheduledMealResponse[]>('/schedule', {
                    params: { from: plan.dateFrom, to: plan.dateTo },
                });
                occupiedKeys = new Set(
                    existingRes.data.map((m) => `${m.scheduledDate}__${m.mealType}`)
                );
            } catch {
                // jeśli pobranie się nie powiedzie, backend i tak pominie zajęte sloty
            }
        }

        const nextDrafts: Record<string, GeneratedDayPlanResponse> = {};
        for (const day of plan.days ?? []) {
            const filteredMeals = options.overwriteExisting
                ? day.meals
                : day.meals.filter((m) => !occupiedKeys.has(`${day.date}__${m.mealType}`));

            if (filteredMeals.length > 0) {
                nextDrafts[day.date] = {
                    ...day,
                    meals: filteredMeals,
                };
            }
        }

        setDraftDays(nextDrafts);

        if (plan.dateFrom) {
            setSelectedDate(parseDateKey(plan.dateFrom));
        }

        if (Object.keys(nextDrafts).length === 0) {
            setSuccessMsg(t('calendar.draft.nothingToFill'));
        }
    };

    const handleApproveDay = async (dateKey: string) => {
        const dayDraft = draftDays[dateKey];
        if (!dayDraft || dayDraft.meals.length === 0) return;

        setApprovingDate(dateKey);
        setError('');
        setSuccessMsg('');
        try {
            const payload: ApplyMealPlanRequest = {
                overwriteExisting: lastGenOptions?.overwriteExisting ?? false,
                items: dayDraft.meals.map((slot) => ({
                    date: dateKey,
                    mealType: slot.mealType,
                    mealId: slot.mealId,
                    servings: slot.servings,
                })),
            };

            await axiosClient.post('/recommendations/apply-plan', payload);

            setDraftDays((prev) => {
                const copy = { ...prev };
                delete copy[dateKey];
                return copy;
            });
            setSuccessMsg(t('calendar.draft.dayApproved', { date: dateKey }));
            await fetchSchedule();
        } catch {
            setError(t('calendar.draft.approveError'));
        } finally {
            setApprovingDate(null);
        }
    };

    const handleApproveAllDrafts = async () => {
        const allItems = Object.values(draftDays).flatMap((day) =>
            day.meals.map((slot) => ({
                date: day.date,
                mealType: slot.mealType,
                mealId: slot.mealId,
                servings: slot.servings,
            }))
        );
        if (allItems.length === 0) return;

        setApprovingDate('ALL');
        setError('');
        setSuccessMsg('');
        try {
            await axiosClient.post('/recommendations/apply-plan', {
                overwriteExisting: lastGenOptions?.overwriteExisting ?? false,
                items: allItems,
            });
            setDraftDays({});
            setDraftWarnings([]);
            setSuccessMsg(t('calendar.draft.allApproved'));
            await fetchSchedule();
        } catch {
            setError(t('calendar.draft.approveError'));
        } finally {
            setApprovingDate(null);
        }
    };

    const handleRejectDay = (dateKey: string) => {
        setDraftDays((prev) => {
            const copy = { ...prev };
            delete copy[dateKey];
            return copy;
        });
    };

    const handleRerollDay = async (dateKey: string) => {
        setRerollingDate(dateKey);
        setError('');
        try {
            const opts = lastGenOptions;
            const res = await axiosClient.post<GeneratedPlanResponse>(
                '/recommendations/generate-plan',
                {
                    dateFrom: dateKey,
                    dateTo: dateKey,
                    mealTypes: opts?.mealTypes ?? visibleMealTypes,
                    mealSource: opts?.mealSource ?? 'ALL',
                    autoScaleServings: opts?.autoScaleServings ?? true,
                    servingsPerMeal: opts?.servingsPerMeal ?? 1.0,
                    prioritizePantry: opts?.prioritizePantry ?? true,
                    calorieTolerancePercent: opts?.calorieTolerancePercent ?? 15,
                }
            );

            const regeneratedDay = res.data.days?.[0];
            if (regeneratedDay) {
                const overwrite = opts?.overwriteExisting ?? false;
                const filteredMeals = overwrite
                    ? regeneratedDay.meals
                    : regeneratedDay.meals.filter(
                        (m) => !(scheduleByDateAndType[`${dateKey}__${m.mealType}`]?.length > 0)
                    );

                setDraftDays((prev) => ({
                    ...prev,
                    [dateKey]: { ...regeneratedDay, meals: filteredMeals },
                }));
            }
        } catch {
            setError(t('calendar.generate.error'));
        } finally {
            setRerollingDate(null);
        }
    };

    const handleUpdateDraftSlot = (
        dateKey: string,
        mealType: MealType,
        newSlot: GeneratedMealSlotResponse | null
    ) => {
        setDraftDays((prev) => {
            const day = prev[dateKey];
            if (!day) return prev;

            const updatedMeals =
                newSlot === null
                    ? day.meals.filter((m) => m.mealType !== mealType)
                    : day.meals.map((m) => (m.mealType === mealType ? newSlot : m));

            if (updatedMeals.length === 0) {
                const copy = { ...prev };
                delete copy[dateKey];
                return copy;
            }

            return {
                ...prev,
                [dateKey]: {
                    ...day,
                    meals: updatedMeals,
                    totalCalories: updatedMeals.reduce((s, m) => s + m.calories, 0),
                    totalProtein: updatedMeals.reduce((s, m) => s + m.protein, 0),
                    totalFats: updatedMeals.reduce((s, m) => s + m.fats, 0),
                    totalCarbs: updatedMeals.reduce((s, m) => s + m.carbs, 0),
                },
            };
        });
    };

    // --- Akcje na zapisanym harmonogramie (UC-5.6) ---
    const handleDeleteScheduled = async (id: string) => {
        setError('');
        setSuccessMsg('');
        try {
            await axiosClient.delete(`/schedule/${id}`);
            setScheduledMeals((prev) => prev.filter((item) => item.id !== id));
            const batchRes = await axiosClient.get<MealPrepBatchResponse[]>('/meal-prep/active');
            setActiveBatches(batchRes.data);
        } catch {
            setError(t('calendar.deleteError'));
        }
    };

    // --- Przenoszenie do Dziennika (opcjonalne, per pozycja lub cały dzień) ---
    const transferSingleToDiary = async (item: ScheduledMealResponse) => {
        const isMeal = Boolean(item.mealId);
        const qty = item.servings > 0 ? item.servings : 1;
        const baseQty = isMeal ? 1 : 100;
        const multiplier = baseQty / qty;

        await addDiaryEntry(item.scheduledDate, {
            mealType: item.mealType,
            sourceType: isMeal ? 'MEAL' : 'INGREDIENT',
            sourceId: item.mealId ?? item.ingredientId ?? item.id,
            name: item.name,
            quantity: qty,
            unit: isMeal ? 'portion' : 'g',
            baseQuantity: baseQty,
            baseCalories: round1(item.calories * multiplier),
            baseProtein: round1(item.protein * multiplier),
            baseFat: round1(item.fats * multiplier),
            baseCarbs: round1(item.carbs * multiplier),
            calories: Math.round(item.calories),
            protein: round1(item.protein),
            fat: round1(item.fats),
            carbs: round1(item.carbs),
        });

        await axiosClient.patch(`/schedule/${item.id}`, { isEaten: true });
    };

    const handleTransferItemToDiary = async (item: ScheduledMealResponse) => {
        setError('');
        try {
            await transferSingleToDiary(item);
            setSuccessMsg(t('calendar.transferredItem', { name: item.name }));
            await fetchSchedule();
        } catch {
            setError(t('calendar.transferError'));
        }
    };

    const handleTransferDayToDiary = async (dateKey: string) => {
        const dayItems = scheduledMeals.filter(
            (m) => m.scheduledDate === dateKey && !isScheduledMealEaten(m)
        );
        if (dayItems.length === 0) return;

        setError('');
        try {
            for (const item of dayItems) {
                await transferSingleToDiary(item);
            }
            setSuccessMsg(t('calendar.transferredDay', { count: dayItems.length }));
            await fetchSchedule();
        } catch {
            setError(t('calendar.transferError'));
        }
    };

    // --- Sumowanie dnia (zapisane + szkic) ---
    const getDaySummary = (dateKey: string) => {
        const dayScheduled = scheduledMeals.filter((m) => m.scheduledDate === dateKey);
        const dayDraft = draftDays[dateKey];
        const overwrite = lastGenOptions?.overwriteExisting ?? false;

        let calories = 0;
        let protein = 0;
        let fats = 0;
        let carbs = 0;

        for (const item of dayScheduled) {
            const replacedByDraft =
                overwrite &&
                Boolean(dayDraft?.meals.some((dm) => dm.mealType === item.mealType));
            if (replacedByDraft) continue;

            calories += item.calories;
            protein += item.protein;
            fats += item.fats;
            carbs += item.carbs;
        }

        if (dayDraft) {
            for (const slot of dayDraft.meals) {
                calories += slot.calories;
                protein += slot.protein;
                fats += slot.fats;
                carbs += slot.carbs;
            }
        }

        return {
            calories: Math.round(calories),
            protein: Math.round(protein),
            fats: Math.round(fats),
            carbs: Math.round(carbs),
        };
    };

    const navigatePeriod = (dir: -1 | 1) => {
        setSelectedDate((prev) => addDays(prev, viewMode === 'week' ? dir * 7 : dir));
    };

    const headingLabel = useMemo(() => {
        if (viewMode === 'day') {
            return new Intl.DateTimeFormat(locale, {
                weekday: 'long',
                day: 'numeric',
                month: 'long',
                year: 'numeric',
            }).format(selectedDate);
        }
        const startFmt = new Intl.DateTimeFormat(locale, {
            day: 'numeric',
            month: 'short',
        }).format(visibleDates[0]);
        const endFmt = new Intl.DateTimeFormat(locale, {
            day: 'numeric',
            month: 'short',
            year: 'numeric',
        }).format(visibleDates[visibleDates.length - 1]);
        return `${startFmt} – ${endFmt}`;
    }, [viewMode, selectedDate, visibleDates, locale]);

    const targetCalories = profile?.targetCalories ?? 0;

    return (
        <div className="max-w-7xl mx-auto mt-2 mb-12 flex flex-col gap-4">
            {/* Górny pasek sterowania */}
            <div className="bg-white rounded-2xl shadow-sm border border-gray-200 px-5 py-4 flex flex-wrap items-center justify-between gap-3">
                <div className="flex flex-wrap items-center gap-3">
                    <div className="flex bg-gray-100 p-1 rounded-xl">
                        <button
                            type="button"
                            onClick={() => setViewMode('week')}
                            className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition cursor-pointer ${
                                viewMode === 'week'
                                    ? 'bg-white text-emerald-700 shadow-sm'
                                    : 'text-gray-600 hover:text-gray-800'
                            }`}
                        >
                            {t('calendar.viewWeek')}
                        </button>
                        <button
                            type="button"
                            onClick={() => setViewMode('day')}
                            className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition cursor-pointer ${
                                viewMode === 'day'
                                    ? 'bg-white text-emerald-700 shadow-sm'
                                    : 'text-gray-600 hover:text-gray-800'
                            }`}
                        >
                            {t('calendar.viewDay')}
                        </button>
                    </div>

                    <div className="flex items-center gap-1.5">
                        <button
                            type="button"
                            onClick={() => navigatePeriod(-1)}
                            className="w-8 h-8 rounded-lg border border-gray-200 hover:bg-gray-50 flex items-center justify-center text-gray-600 cursor-pointer"
                            aria-label={t('diary.prevDay')}
                        >
                            ‹
                        </button>
                        <span className="text-sm sm:text-base font-bold text-gray-800 px-2 min-w-44 text-center capitalize">
                            {headingLabel}
                        </span>
                        <button
                            type="button"
                            onClick={() => navigatePeriod(1)}
                            className="w-8 h-8 rounded-lg border border-gray-200 hover:bg-gray-50 flex items-center justify-center text-gray-600 cursor-pointer"
                            aria-label={t('diary.nextDay')}
                        >
                            ›
                        </button>
                    </div>

                    <button
                        type="button"
                        onClick={() => setSelectedDate(new Date())}
                        className="px-3 py-1.5 rounded-lg text-xs font-semibold text-emerald-700 bg-emerald-50 hover:bg-emerald-100 transition cursor-pointer"
                    >
                        {t('diary.today')}
                    </button>

                    <input
                        type="date"
                        value={toDateKey(selectedDate)}
                        onChange={(e) => {
                            if (e.target.value) setSelectedDate(parseDateKey(e.target.value));
                        }}
                        className="border border-gray-200 rounded-lg px-2.5 py-1.5 text-xs text-gray-700 focus:outline-none focus:border-emerald-500"
                    />
                </div>

                <div className="flex flex-wrap items-center gap-2">
                    <button
                        type="button"
                        onClick={() => setShowMealPrepModal(true)}
                        className="px-3.5 py-2 rounded-xl text-xs sm:text-sm font-semibold text-gray-700 bg-gray-100 hover:bg-gray-200 transition cursor-pointer"
                    >
                        🍲 {t('calendar.prep.button')}
                        {activeBatches.length > 0 && ` (${activeBatches.length})`}
                    </button>

                    <button
                        type="button"
                        onClick={() => setShowGenerateModal(true)}
                        className="px-4 py-2 rounded-xl text-xs sm:text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer"
                    >
                        ✨ {t('calendar.generate.button')}
                    </button>
                </div>
            </div>

            {error && (
                <div className="bg-red-50 border border-red-200 text-red-700 text-sm px-4 py-3 rounded-xl">
                    {error}
                </div>
            )}
            {successMsg && (
                <div className="bg-emerald-50 border border-emerald-200 text-emerald-800 text-sm font-medium px-4 py-3 rounded-xl">
                    {successMsg}
                </div>
            )}

            {/* Pasek trybu podglądu wygenerowanego planu */}
            {draftDayCount > 0 && (
                <div className="bg-amber-50 border border-amber-300 rounded-2xl px-5 py-3.5 flex flex-wrap items-center justify-between gap-3">
                    <div className="flex flex-col gap-0.5">
                        <span className="text-sm font-bold text-amber-900">
                            {t('calendar.draft.bannerTitle', { count: draftDayCount })}
                        </span>
                        <span className="text-xs text-amber-800">
                            {t('calendar.draft.bannerHint')}
                        </span>
                        {draftWarnings.length > 0 && (
                            <span className="text-xs text-red-700 mt-1">
                                ⚠ {draftWarnings.join(' · ')}
                            </span>
                        )}
                    </div>

                    <div className="flex items-center gap-2">
                        <button
                            type="button"
                            disabled={approvingDate !== null}
                            onClick={handleApproveAllDrafts}
                            className="px-4 py-2 rounded-xl text-xs font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer disabled:opacity-50"
                        >
                            ✓ {t('calendar.draft.approveAll')}
                        </button>
                        <button
                            type="button"
                            onClick={() => {
                                setDraftDays({});
                                setDraftWarnings([]);
                            }}
                            className="px-3.5 py-2 rounded-xl text-xs font-semibold text-gray-700 bg-white border border-gray-300 hover:bg-gray-100 transition cursor-pointer"
                        >
                            {t('calendar.draft.discardAll')}
                        </button>
                    </div>
                </div>
            )}

            {/* Siatka kalendarza (widok tygodniowy lub dzienny) */}
            {loading ? (
                <div className="bg-white rounded-2xl border border-gray-200 p-10 text-center text-gray-500 text-sm">
                    {t('common.loading')}
                </div>
            ) : (
                <div className="overflow-x-auto pb-2">
                    <div
                        className={`grid gap-3 ${
                            viewMode === 'week'
                                ? 'grid-cols-7 min-w-[1040px]'
                                : 'grid-cols-1 max-w-3xl mx-auto'
                        }`}
                    >
                        {visibleDates.map((dateObj) => {
                            const dateKey = toDateKey(dateObj);
                            const isToday = dateKey === todayKey;
                            const dayDraft = draftDays[dateKey];
                            const hasDraft = Boolean(dayDraft && dayDraft.meals.length > 0);
                            const summary = getDaySummary(dateKey);
                            const uneatenSavedCount = scheduledMeals.filter(
                                (m) => m.scheduledDate === dateKey && !isScheduledMealEaten(m)
                            ).length;

                            const weekdayName = new Intl.DateTimeFormat(locale, {
                                weekday: viewMode === 'week' ? 'short' : 'long',
                            }).format(dateObj);
                            const dayNum = new Intl.DateTimeFormat(locale, {
                                day: 'numeric',
                                month: 'short',
                            }).format(dateObj);

                            return (
                                <div
                                    key={dateKey}
                                    className={`bg-white rounded-2xl border flex flex-col overflow-hidden ${
                                        hasDraft
                                            ? 'border-amber-400 shadow-sm'
                                            : isToday
                                                ? 'border-emerald-500 shadow-sm'
                                                : 'border-gray-200'
                                    }`}
                                >
                                    {/* Nagłówek dnia */}
                                    <div
                                        className={`px-3 py-2.5 border-b flex flex-col gap-1.5 ${
                                            isToday
                                                ? 'bg-emerald-50 border-emerald-200'
                                                : hasDraft
                                                    ? 'bg-amber-50/70 border-amber-200'
                                                    : 'bg-gray-50 border-gray-200'
                                        }`}
                                    >
                                        <div className="flex items-center justify-between gap-1">
                                            <button
                                                type="button"
                                                onClick={() => {
                                                    setSelectedDate(dateObj);
                                                    setViewMode('day');
                                                }}
                                                className="text-left cursor-pointer hover:text-emerald-700"
                                            >
                                                <div className="text-[11px] font-semibold uppercase text-gray-500">
                                                    {weekdayName}
                                                </div>
                                                <div className="text-sm font-bold text-gray-800">
                                                    {dayNum}
                                                </div>
                                            </button>

                                            {uneatenSavedCount > 0 && !hasDraft && (
                                                <button
                                                    type="button"
                                                    onClick={() =>
                                                        handleTransferDayToDiary(dateKey)
                                                    }
                                                    title={t('calendar.transferDayHint')}
                                                    className="text-[11px] px-2 py-1 rounded-lg bg-white border border-emerald-200 text-emerald-700 font-semibold hover:bg-emerald-600 hover:text-white transition cursor-pointer"
                                                >
                                                    → {t('nav.diary')}
                                                </button>
                                            )}
                                        </div>

                                        {/* Akcje zatwierdzania dnia ze szkicu (UC-5.8) */}
                                        {hasDraft && (
                                            <div className="flex flex-wrap gap-1 pt-1">
                                                <button
                                                    type="button"
                                                    disabled={approvingDate !== null}
                                                    onClick={() => handleApproveDay(dateKey)}
                                                    className="flex-1 px-2 py-1 rounded-md text-[11px] font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer disabled:opacity-50"
                                                >
                                                    {approvingDate === dateKey
                                                        ? '...'
                                                        : `✓ ${t('calendar.draft.approveDay')}`}
                                                </button>
                                                <button
                                                    type="button"
                                                    disabled={rerollingDate === dateKey}
                                                    onClick={() => handleRerollDay(dateKey)}
                                                    title={t('calendar.draft.rerollDay')}
                                                    className="px-2 py-1 rounded-md text-[11px] font-semibold bg-white border border-amber-300 text-amber-800 hover:bg-amber-100 transition cursor-pointer disabled:opacity-50"
                                                >
                                                    ↻
                                                </button>
                                                <button
                                                    type="button"
                                                    onClick={() => handleRejectDay(dateKey)}
                                                    title={t('calendar.draft.rejectDay')}
                                                    className="px-2 py-1 rounded-md text-[11px] font-semibold bg-white border border-red-200 text-red-600 hover:bg-red-50 transition cursor-pointer"
                                                >
                                                    ✕
                                                </button>
                                            </div>
                                        )}
                                    </div>

                                    {/* Sloty pór posiłków */}
                                    <div className="flex-1 divide-y divide-gray-100">
                                        {visibleMealTypes.map((mealType) => {
                                            const savedItems =
                                                scheduleByDateAndType[`${dateKey}__${mealType}`] ??
                                                [];
                                            const draftSlot = dayDraft?.meals.find(
                                                (m) => m.mealType === mealType
                                            );

                                            return (
                                                <div
                                                    key={mealType}
                                                    className="p-2.5 flex flex-col gap-1.5 min-h-[86px]"
                                                >
                                                    <div className="flex items-center justify-between gap-1">
                                                        <span className="text-[10px] font-bold uppercase tracking-wide text-gray-400">
                                                            {t(`mealTypes.${mealType}`)}
                                                        </span>
                                                        <div className="flex items-center gap-1">
                                                            <button
                                                                type="button"
                                                                onClick={() =>
                                                                    setSlotModal({
                                                                        date: dateKey,
                                                                        mealType,
                                                                        initialTab: 'recommend',
                                                                    })
                                                                }
                                                                title={t('calendar.slot.tabRecommend')}
                                                                className="text-[11px] px-1.5 py-0.5 rounded text-gray-400 hover:text-emerald-700 hover:bg-emerald-50 transition cursor-pointer"
                                                            >
                                                                🎲
                                                            </button>
                                                            <button
                                                                type="button"
                                                                onClick={() =>
                                                                    setSlotModal({
                                                                        date: dateKey,
                                                                        mealType,
                                                                        initialTab: 'manual',
                                                                    })
                                                                }
                                                                title={t('calendar.slot.addTitle')}
                                                                className="text-xs font-bold px-1.5 py-0.5 rounded text-gray-400 hover:text-emerald-700 hover:bg-emerald-50 transition cursor-pointer"
                                                            >
                                                                +
                                                            </button>
                                                        </div>
                                                    </div>

                                                    {/* Zapisane posiłki */}
                                                    {savedItems.map((item) => {
                                                        const eaten = isScheduledMealEaten(item);
                                                        const isPrep =
                                                            isScheduledMealPrepDay(item) ||
                                                            Boolean(item.batchId);

                                                        return (
                                                            <div
                                                                key={item.id}
                                                                className={`p-2 rounded-lg border text-xs flex flex-col gap-1 ${
                                                                    eaten
                                                                        ? 'bg-emerald-50/50 border-emerald-200'
                                                                        : 'bg-gray-50 border-gray-200'
                                                                }`}
                                                            >
                                                                <div className="font-semibold text-gray-800 leading-tight flex items-start justify-between gap-1">
                                                                    <span className="break-words">
                                                                        {isPrep && (
                                                                            <span
                                                                                title="Meal Prep"
                                                                                className="mr-1"
                                                                            >
                                                                                🍲
                                                                            </span>
                                                                        )}
                                                                        {item.name}
                                                                    </span>
                                                                    {eaten && (
                                                                        <span
                                                                            title={t(
                                                                                'calendar.inDiaryBadge'
                                                                            )}
                                                                            className="text-[10px] px-1.5 py-0.5 rounded bg-emerald-100 text-emerald-800 shrink-0"
                                                                        >
                                                                            ✓
                                                                        </span>
                                                                    )}
                                                                </div>

                                                                <div className="text-[11px] text-gray-500">
                                                                    <strong className="text-emerald-700">
                                                                        {Math.round(item.calories)}{' '}
                                                                        kcal
                                                                    </strong>{' '}
                                                                    · {round1(item.servings)}{' '}
                                                                    {item.mealId
                                                                        ? t('units.portion')
                                                                        : item.unit || 'g'}
                                                                    {viewMode === 'day' && (
                                                                        <span>
                                                                            {' '}
                                                                            ·{' '}
                                                                            {t('macros.proteinShort')}{' '}
                                                                            {round1(item.protein)}g ·{' '}
                                                                            {t('macros.fatShort')}{' '}
                                                                            {round1(item.fats)}g ·{' '}
                                                                            {t('macros.carbsShort')}{' '}
                                                                            {round1(item.carbs)}g
                                                                        </span>
                                                                    )}
                                                                </div>

                                                                <div className="flex flex-wrap items-center gap-2 pt-0.5 text-[11px]">
                                                                    <button
                                                                        type="button"
                                                                        onClick={() =>
                                                                            setSlotModal({
                                                                                date: dateKey,
                                                                                mealType,
                                                                                initialTab: 'edit',
                                                                                editingScheduled:
                                                                                item,
                                                                            })
                                                                        }
                                                                        className="text-gray-500 hover:text-emerald-700 cursor-pointer"
                                                                    >
                                                                        {t('pantry.edit')}
                                                                    </button>
                                                                    <button
                                                                        type="button"
                                                                        onClick={() =>
                                                                            setSlotModal({
                                                                                date: dateKey,
                                                                                mealType,
                                                                                initialTab:
                                                                                    'recommend',
                                                                                replaceScheduledMealId:
                                                                                item.id,
                                                                            })
                                                                        }
                                                                        className="text-gray-500 hover:text-emerald-700 cursor-pointer"
                                                                    >
                                                                        {t('calendar.slot.swap')}
                                                                    </button>
                                                                    {!eaten && (
                                                                        <button
                                                                            type="button"
                                                                            onClick={() =>
                                                                                handleTransferItemToDiary(
                                                                                    item
                                                                                )
                                                                            }
                                                                            className="text-emerald-700 hover:underline cursor-pointer"
                                                                        >
                                                                            → {t('nav.diary')}
                                                                        </button>
                                                                    )}
                                                                    <button
                                                                        type="button"
                                                                        onClick={() =>
                                                                            handleDeleteScheduled(
                                                                                item.id
                                                                            )
                                                                        }
                                                                        className="text-red-500 hover:text-red-700 ml-auto cursor-pointer"
                                                                    >
                                                                        ×
                                                                    </button>
                                                                </div>
                                                            </div>
                                                        );
                                                    })}

                                                    {/* Szkic wygenerowanego slotu */}
                                                    {draftSlot && (
                                                        <div className="p-2 rounded-lg border-2 border-dashed border-amber-400 bg-amber-50/50 text-xs flex flex-col gap-1">
                                                            <div className="flex items-start justify-between gap-1">
                                                                <span className="font-semibold text-gray-800 leading-tight">
                                                                    {draftSlot.mealName}
                                                                </span>
                                                                <span className="text-[10px] px-1.5 py-0.5 rounded bg-amber-200/80 text-amber-900 font-semibold shrink-0">
                                                                    {t('calendar.draft.badge')}
                                                                </span>
                                                            </div>

                                                            <div className="text-[11px] text-gray-600">
                                                                <strong className="text-emerald-700">
                                                                    {Math.round(draftSlot.calories)}{' '}
                                                                    kcal
                                                                </strong>{' '}
                                                                · {round1(draftSlot.servings)}{' '}
                                                                {t('units.portion')}
                                                                {viewMode === 'day' && (
                                                                    <span>
                                                                        {' '}
                                                                        ·{' '}
                                                                        {t('macros.proteinShort')}{' '}
                                                                        {round1(draftSlot.protein)}g
                                                                        · {t('macros.fatShort')}{' '}
                                                                        {round1(draftSlot.fats)}g ·{' '}
                                                                        {t('macros.carbsShort')}{' '}
                                                                        {round1(draftSlot.carbs)}g
                                                                    </span>
                                                                )}
                                                            </div>

                                                            {draftSlot.expiringSoonIngredients
                                                                ?.length > 0 && (
                                                                <span className="text-[10px] px-1.5 py-0.5 rounded bg-amber-100 text-amber-800 font-semibold w-fit">
                                                                    Zero Waste:{' '}
                                                                    {draftSlot.expiringSoonIngredients.join(
                                                                        ', '
                                                                    )}
                                                                </span>
                                                            )}

                                                            <div className="flex items-center gap-2 pt-0.5 text-[11px]">
                                                                <button
                                                                    type="button"
                                                                    onClick={() =>
                                                                        setSlotModal({
                                                                            date: dateKey,
                                                                            mealType,
                                                                            initialTab: 'recommend',
                                                                            draftSlot,
                                                                        })
                                                                    }
                                                                    className="text-emerald-700 font-semibold hover:underline cursor-pointer"
                                                                >
                                                                    {t('calendar.slot.swap')}
                                                                </button>
                                                                <button
                                                                    type="button"
                                                                    onClick={() =>
                                                                        handleUpdateDraftSlot(
                                                                            dateKey,
                                                                            mealType,
                                                                            null
                                                                        )
                                                                    }
                                                                    className="text-red-500 hover:text-red-700 ml-auto cursor-pointer"
                                                                >
                                                                    ×
                                                                </button>
                                                            </div>
                                                        </div>
                                                    )}
                                                </div>
                                            );
                                        })}
                                    </div>

                                    {/* Stopka z podsumowaniem dnia */}
                                    <div className="px-3 py-2.5 bg-gray-50 border-t border-gray-200 text-xs flex flex-col gap-1">
                                        <div className="flex items-center justify-between">
                                            <span className="font-bold text-gray-800">
                                                {summary.calories} kcal
                                            </span>
                                            {targetCalories > 0 && (
                                                <span className="text-[11px] text-gray-500">
                                                    / {Math.round(targetCalories)}
                                                </span>
                                            )}
                                        </div>

                                        {targetCalories > 0 && (
                                            <div className="w-full h-1.5 bg-gray-200 rounded-full overflow-hidden">
                                                <div
                                                    className={`h-full transition-all ${
                                                        summary.calories > targetCalories * 1.15
                                                            ? 'bg-red-500'
                                                            : 'bg-emerald-600'
                                                    }`}
                                                    style={{
                                                        width: `${progressPercent(
                                                            summary.calories,
                                                            targetCalories
                                                        )}%`,
                                                    }}
                                                />
                                            </div>
                                        )}

                                        <div className="text-[11px] text-gray-500 flex justify-between">
                                            <span>
                                                {t('macros.proteinShort')} {summary.protein}g
                                            </span>
                                            <span>
                                                {t('macros.fatShort')} {summary.fats}g
                                            </span>
                                            <span>
                                                {t('macros.carbsShort')} {summary.carbs}g
                                            </span>
                                        </div>
                                    </div>
                                </div>
                            );
                        })}
                    </div>
                </div>
            )}

            {/* Modale */}
            {showGenerateModal && (
                <GeneratePlanModal
                    initialDate={toDateKey(selectedDate)}
                    defaultMealTypes={visibleMealTypes}
                    onClose={() => setShowGenerateModal(false)}
                    onGenerated={handlePlanGenerated}
                />
            )}

            {showMealPrepModal && (
                <MealPrepModal
                    initialDate={toDateKey(selectedDate)}
                    activeBatches={activeBatches}
                    onClose={() => setShowMealPrepModal(false)}
                    onChanged={fetchSchedule}
                />
            )}

            {slotModal && (
                <ScheduleSlotModal
                    date={slotModal.date}
                    mealType={slotModal.mealType}
                    initialTab={slotModal.initialTab}
                    editingScheduled={slotModal.editingScheduled}
                    replaceScheduledMealId={slotModal.replaceScheduledMealId}
                    draftSlot={slotModal.draftSlot}
                    activeBatches={activeBatches}
                    onClose={() => setSlotModal(null)}
                    onScheduleChanged={async () => {
                        setSlotModal(null);
                        await fetchSchedule();
                    }}
                    onDraftSlotSelected={
                        slotModal.draftSlot
                            ? (newSlot) => {
                                handleUpdateDraftSlot(
                                    slotModal.date,
                                    slotModal.mealType,
                                    newSlot
                                );
                                setSlotModal(null);
                            }
                            : undefined
                    }
                />
            )}
        </div>
    );
}