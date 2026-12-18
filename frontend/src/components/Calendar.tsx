import { useState, useEffect, useMemo, useCallback, useRef } from 'react';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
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
import PantryConsumeModal from './PantryConsumeModal';
import MealDetailsModal from './MealDetailsModal';
import {
    hasPantryConsumption,
    type PantryConsumeSkipped,
    type PantryConsumptionPreview,
} from '../types/pantry';
import { translatePlanWarning } from '../utils/mealSource';
import { localizedName } from '../utils/localizedName';
import { loadCalendarDraft, saveCalendarDraft } from '../utils/calendarDraft';
import { isOverTarget, progressPercent } from '../utils/nutrition';
import { DiceIcon, PotIcon } from './Icons';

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
    replaceScheduledTime?: string | null;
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

export default function Calendar() {
    const { t, i18n } = useTranslation();
    const locale = i18n.language.startsWith('pl') ? 'pl-PL' : 'en-US';
    const isEn = i18n.language.startsWith('en');

    // Phones open the day view: seven day columns do not fit on a narrow screen
    const [viewMode, setViewMode] = useState<ViewMode>(() =>
        window.matchMedia('(max-width: 639px)').matches ? 'day' : 'week'
    );
    const [selectedDate, setSelectedDate] = useState<Date>(() => new Date());

    const [profile, setProfile] = useState<DietProfileSummary | null>(null);
    const [scheduledMeals, setScheduledMeals] = useState<ScheduledMealResponse[]>([]);
    // Food added directly in the diary: not shown as planned, only counted in the day's diary total
    const [diaryOnlyMeals, setDiaryOnlyMeals] = useState<ScheduledMealResponse[]>([]);
    const [activeBatches, setActiveBatches] = useState<MealPrepBatchResponse[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [successMsg, setSuccessMsg] = useState('');

    // Generated plan preview (approved day by day or all at once)
    // Restored from sessionStorage, so the preview survives leaving the Calendar page
    const [storedDraft] = useState(() => loadCalendarDraft());
    const [draftDays, setDraftDays] = useState<Record<string, GeneratedDayPlanResponse>>(
        () => storedDraft?.draftDays ?? {}
    );
    const [draftWarnings, setDraftWarnings] = useState<string[]>(() => storedDraft?.draftWarnings ?? []);
    const [lastGenOptions, setLastGenOptions] = useState<GenerationOptionsSnapshot | null>(
        () => storedDraft?.lastGenOptions ?? null
    );
    const [approvingDate, setApprovingDate] = useState<string | null>(null);
    // Preview days that are being regenerated right now (one request per day at a time)
    const [rerollingDates, setRerollingDates] = useState<string[]>([]);
    const rerollInFlight = useRef<Set<string>>(new Set());
    // Bumped on every new plan, so late regeneration responses for an old plan are ignored
    const planVersion = useRef(0);
    // Meal ids already shown for each preview day, skipped when that day is regenerated again
    const [rerollSeen, setRerollSeen] = useState<Record<string, string[]>>(() => storedDraft?.rerollSeen ?? {});

    useEffect(() => {
        saveCalendarDraft({ draftDays, draftWarnings, lastGenOptions, rerollSeen });
    }, [draftDays, draftWarnings, lastGenOptions, rerollSeen]);
    const [showAllWarnings, setShowAllWarnings] = useState(false);

    // Modals
    const [showGenerateModal, setShowGenerateModal] = useState(false);
    const [showMealPrepModal, setShowMealPrepModal] = useState(false);
    const [slotModal, setSlotModal] = useState<SlotModalState | null>(null);
    /** Planned meal whose ingredients and recipe are shown */
    const [detailsItem, setDetailsItem] = useState<ScheduledMealResponse | null>(null);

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
                setScheduledMeals(schedRes.value.data.filter((m) => !m.addedInDiary));
                setDiaryOnlyMeals(schedRes.value.data.filter((m) => m.addedInDiary));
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
        const loadProfile = async () => {
            await fetchProfile();
        };
        loadProfile();
    }, [fetchProfile]);

    useEffect(() => {
        const loadSchedule = async () => {
            await fetchSchedule();
        };
        loadSchedule();
    }, [fetchSchedule]);

    const scheduleByDateAndType = useMemo(() => {
        const map: Record<string, ScheduledMealResponse[]> = {};
        for (const item of scheduledMeals) {
            const key = `${item.scheduledDate}__${item.mealType}`;
            if (!map[key]) map[key] = [];
            map[key].push(item);
        }
        // Entries with a time go first, in time order; the rest keep the order they were added in
        for (const list of Object.values(map)) {
            list.sort((a, b) => {
                if (a.scheduledTime && b.scheduledTime) {
                    return a.scheduledTime.localeCompare(b.scheduledTime);
                }
                if (a.scheduledTime) return -1;
                if (b.scheduledTime) return 1;
                return 0;
            });
        }
        return map;
    }, [scheduledMeals]);

    const draftDayCount = Object.keys(draftDays).length;

    // --- Generated preview handling ---
    const handlePlanGenerated = async (
        plan: GeneratedPlanResponse,
        options: GenerationOptionsSnapshot
    ) => {
        setShowGenerateModal(false);
        setError('');
        setSuccessMsg('');
        setLastGenOptions(options);
        setDraftWarnings(plan.warnings ?? []);
        setRerollSeen({});
        planVersion.current += 1;

        let occupiedKeys = new Set<string>();
        if (!options.overwriteExisting) {
            try {
                const existingRes = await axiosClient.get<ScheduledMealResponse[]>('/schedule', {
                    params: { from: plan.dateFrom, to: plan.dateTo },
                });
                occupiedKeys = new Set(
                    existingRes.data
                        .filter((m) => !m.addedInDiary)
                        .map((m) => `${m.scheduledDate}__${m.mealType}`)
                );
            } catch {
                // if this request fails, the backend still skips occupied slots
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
            setSuccessMsg(
                t('calendar.draft.dayApproved', {
                    date: new Intl.DateTimeFormat(locale, {
                        day: 'numeric',
                        month: 'long',
                    }).format(parseDateKey(dateKey)),
                })
            );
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
        // Ignore clicks while this day is still waiting for its previous result
        if (rerollInFlight.current.has(dateKey)) return;
        rerollInFlight.current.add(dateKey);
        setRerollingDates((prev) => [...prev, dateKey]);
        const versionAtStart = planVersion.current;
        setError('');
        try {
            const opts = lastGenOptions;
            const currentIds = (draftDays[dateKey]?.meals ?? []).map((m) => m.mealId);
            const seenIds = Array.from(new Set([...(rerollSeen[dateKey] ?? []), ...currentIds]));
            // Meals on the other preview days, so the new day does not repeat them
            const contextMeals = Object.values(draftDays)
                .filter((day) => day.date !== dateKey)
                .flatMap((day) => day.meals.map((m) => ({ date: day.date, mealId: m.mealId })));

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
                    calorieTolerancePercent: opts?.calorieTolerancePercent ?? 5,
                    excludeMealIds: seenIds,
                    contextMeals,
                }
            );

            const regeneratedDay = res.data.days?.[0];
            if (regeneratedDay && versionAtStart === planVersion.current) {
                const newIds = regeneratedDay.meals.map((m) => m.mealId);
                // When every meal was already seen, the pool is used up: start a new round
                const exhausted = newIds.every((id) => seenIds.includes(id));
                setRerollSeen((prev) => ({
                    ...prev,
                    [dateKey]: exhausted ? newIds : Array.from(new Set([...seenIds, ...newIds])),
                }));

                const overwrite = opts?.overwriteExisting ?? false;
                const filteredMeals = overwrite
                    ? regeneratedDay.meals
                    : regeneratedDay.meals.filter(
                        (m) => !(scheduleByDateAndType[`${dateKey}__${m.mealType}`]?.length > 0)
                    );

                // Skip days that were approved or rejected while waiting for the result
                setDraftDays((prev) => (prev[dateKey]
                    ? { ...prev, [dateKey]: { ...regeneratedDay, meals: filteredMeals } }
                    : prev));
            }
        } catch {
            setError(t('calendar.generate.error'));
        } finally {
            rerollInFlight.current.delete(dateKey);
            setRerollingDates((prev) => prev.filter((d) => d !== dateKey));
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

    // --- Actions on the saved schedule ---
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

    // --- Moving meals to the diary (stored in the schedule as isEaten) ---
    const [markingIds, setMarkingIds] = useState<string[]>([]);

    // Returns the ids that were actually moved
    const setEatenFlag = async (ids: string[], eaten: boolean): Promise<string[]> => {
        if (ids.length === 0) return [];
        setError('');
        setSuccessMsg('');
        setMarkingIds((prev) => [...prev, ...ids]);
        try {
            const results = await Promise.allSettled(
                ids.map((id) =>
                    axiosClient.patch<ScheduledMealResponse>(`/schedule/${id}`, { isEaten: eaten })
                )
            );
            const updated = new Map<string, ScheduledMealResponse>();
            for (const r of results) {
                if (r.status === 'fulfilled') updated.set(r.value.data.id, r.value.data);
            }
            setScheduledMeals((prev) => prev.map((m) => updated.get(m.id) ?? m));

            if (updated.size < ids.length) {
                setError(t('calendar.eaten.error'));
            } else if (ids.length > 1) {
                setSuccessMsg(t('calendar.eaten.dayMarked', { count: ids.length }));
            }
            return [...updated.keys()];
        } finally {
            setMarkingIds((prev) => prev.filter((id) => !ids.includes(id)));
        }
    };

    // --- Taking eaten meals out of the pantry ---
    const [consumePrompt, setConsumePrompt] = useState<{
        ids: string[];
        preview: PantryConsumptionPreview;
    } | null>(null);
    const [consumeBusy, setConsumeBusy] = useState(false);

    // Asks which pantry products the meals used before moving them; without matching products they move at once
    const moveToDiary = async (ids: string[]) => {
        if (ids.length === 0) return;
        setError('');
        setSuccessMsg('');
        setMarkingIds((prev) => [...prev, ...ids]);
        let preview: PantryConsumptionPreview | null = null;
        try {
            const res = await axiosClient.post<PantryConsumptionPreview>('/pantry/consumption/preview', {
                scheduledMealIds: ids,
            });
            preview = res.data;
        } catch {
            // Without a preview the meal is moved without the pantry step
        } finally {
            setMarkingIds((prev) => prev.filter((id) => !ids.includes(id)));
        }

        if (preview && hasPantryConsumption(preview)) {
            setConsumePrompt({ ids, preview });
        } else {
            await setEatenFlag(ids, true);
        }
    };

    const handleConsumeSkip = async () => {
        if (!consumePrompt) return;
        const { ids } = consumePrompt;
        setConsumePrompt(null);
        await setEatenFlag(ids, true);
    };

    const handleConsumeConfirm = async (skipped: PantryConsumeSkipped[]) => {
        if (!consumePrompt) return;
        setConsumeBusy(true);
        try {
            const moved = await setEatenFlag(consumePrompt.ids, true);
            if (moved.length > 0) {
                await axiosClient.post('/pantry/consumption', { scheduledMealIds: moved, skipped });
            }
        } catch {
            setError(t('pantryConsume.error'));
        } finally {
            setConsumeBusy(false);
            setConsumePrompt(null);
        }
    };

    // Moving a meal back out of the diary returns its products to the pantry on the server
    const handleToggleEaten = (item: ScheduledMealResponse) =>
        isScheduledMealEaten(item) ? setEatenFlag([item.id], false) : moveToDiary([item.id]);

    const handleMarkDayEaten = (dateKey: string) =>
        moveToDiary(
            scheduledMeals
                .filter((m) => m.scheduledDate === dateKey && !isScheduledMealEaten(m))
                .map((m) => m.id)
        );

    // --- Day totals (saved + draft) ---
    const getDaySummary = (dateKey: string) => {
        const dayScheduled = scheduledMeals.filter((m) => m.scheduledDate === dateKey);
        const dayDraft = draftDays[dateKey];
        const overwrite = lastGenOptions?.overwriteExisting ?? false;

        let calories = 0;
        let protein = 0;
        let fats = 0;
        let carbs = 0;
        let eatenCalories = 0;

        for (const item of dayScheduled) {
            const replacedByDraft =
                overwrite &&
                Boolean(dayDraft?.meals.some((dm) => dm.mealType === item.mealType));
            if (replacedByDraft) continue;

            calories += item.calories;
            protein += item.protein;
            fats += item.fats;
            carbs += item.carbs;
            if (isScheduledMealEaten(item)) eatenCalories += item.calories;
        }

        for (const item of diaryOnlyMeals) {
            if (item.scheduledDate === dateKey) eatenCalories += item.calories;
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
            eatenCalories: Math.round(eatenCalories),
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
        <div className="max-w-[1680px] mx-auto mt-2 mb-12 flex flex-col gap-4">
            {/* Top toolbar */}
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
                        title={t('calendar.prep.buttonHint')}
                        className="px-3.5 py-2 rounded-xl text-xs sm:text-sm font-semibold text-gray-700 bg-gray-100 hover:bg-gray-200 transition cursor-pointer"
                    >
                        {t('calendar.prep.button')}
                        {activeBatches.length > 0 && ` (${activeBatches.length})`}
                    </button>

                    <button
                        type="button"
                        onClick={() => setShowGenerateModal(true)}
                        title={t('calendar.generate.buttonHint')}
                        className="px-4 py-2 rounded-xl text-xs sm:text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer"
                    >
                        {t('calendar.generate.button')}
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

            {/* Generated plan preview banner */}
            {draftDayCount > 0 && (
                <div className="bg-amber-50 border border-amber-300 rounded-2xl px-5 py-3.5 flex flex-wrap items-center justify-between gap-3">
                    <div className="flex flex-col gap-0.5">
                        <span className="text-sm font-bold text-amber-900">
                            {t('calendar.draft.bannerTitle', { count: draftDayCount })}
                        </span>
                        <span className="text-xs text-amber-800">
                            {t('calendar.draft.bannerHint')}
                        </span>
                        {lastGenOptions && (
                            <span className="text-xs text-amber-800">
                                {t('calendar.draft.sourceUsed')}:{' '}
                                <strong>
                                    {t(`calendar.generate.sources.${lastGenOptions.mealSource}`)}
                                </strong>
                            </span>
                        )}
                        {draftWarnings.length > 0 && (
                            <ul className="text-xs text-red-700 mt-1 list-none flex flex-col gap-0.5">
                                {(showAllWarnings ? draftWarnings : draftWarnings.slice(0, 3)).map(
                                    (w, i) => (
                                        <li key={i}>⚠ {translatePlanWarning(w, t)}</li>
                                    )
                                )}
                                {draftWarnings.length > 3 && (
                                    <li>
                                        <button
                                            type="button"
                                            onClick={() => setShowAllWarnings((v) => !v)}
                                            className="underline cursor-pointer"
                                        >
                                            {showAllWarnings
                                                ? t('calendar.draft.hideWarnings')
                                                : t('calendar.draft.moreWarnings', {
                                                    count: draftWarnings.length - 3,
                                                })}
                                        </button>
                                    </li>
                                )}
                            </ul>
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

            {/* Calendar grid (week or day view) */}
            {loading ? (
                <div className="bg-white rounded-2xl border border-gray-200 p-10 text-center text-gray-500 text-sm">
                    {t('common.loading')}
                </div>
            ) : (
                <div className="overflow-x-auto pb-2">
                    <div
                        className={`grid gap-3 ${
                            viewMode === 'week'
                                ? 'grid-cols-7 min-w-[1180px]'
                                : 'grid-cols-1 max-w-4xl mx-auto'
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
                                    {/* Day header */}
                                    <div
                                        className={`px-3 py-2.5 border-b flex flex-col gap-1.5 ${
                                            isToday
                                                ? 'bg-emerald-50 border-emerald-200'
                                                : hasDraft
                                                    ? 'bg-amber-50/70 border-amber-200'
                                                    : 'bg-gray-50 border-gray-200'
                                        }`}
                                    >
                                        <div
                                            className={`flex gap-1.5 ${
                                                viewMode === 'week'
                                                    ? 'flex-col items-stretch'
                                                    : 'items-center justify-between'
                                            }`}
                                        >
                                            <button
                                                type="button"
                                                onClick={() => {
                                                    setSelectedDate(dateObj);
                                                    setViewMode('day');
                                                }}
                                                className="text-left cursor-pointer hover:text-emerald-700"
                                            >
                                                <div className="text-xs font-semibold uppercase text-gray-500">
                                                    {weekdayName}
                                                </div>
                                                <div className="text-base font-bold text-gray-800 whitespace-nowrap">
                                                    {dayNum}
                                                </div>
                                            </button>

                                            {uneatenSavedCount > 0 && !hasDraft && (
                                                <button
                                                    type="button"
                                                    onClick={() => handleMarkDayEaten(dateKey)}
                                                    title={t('calendar.eaten.markDayHint')}
                                                    className="text-xs px-2 py-1 rounded-lg bg-white border border-emerald-200 text-emerald-700 font-semibold hover:bg-emerald-600 hover:text-white transition cursor-pointer"
                                                >
                                                    → {t('calendar.eaten.markDay')}
                                                </button>
                                            )}
                                        </div>

                                        {/* Draft day approval actions */}
                                        {hasDraft && (
                                            <div className="flex flex-wrap gap-1 pt-1">
                                                <button
                                                    type="button"
                                                    disabled={approvingDate !== null}
                                                    onClick={() => handleApproveDay(dateKey)}
                                                    className="flex-1 px-2 py-1 rounded-md text-xs font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer disabled:opacity-50"
                                                >
                                                    {approvingDate === dateKey
                                                        ? '...'
                                                        : `✓ ${t('calendar.draft.approveDay')}`}
                                                </button>
                                                <button
                                                    type="button"
                                                    disabled={rerollingDates.includes(dateKey)}
                                                    onClick={() => handleRerollDay(dateKey)}
                                                    title={t('calendar.draft.rerollDay')}
                                                    className="px-2 py-1 rounded-md text-xs font-semibold bg-white border border-amber-300 text-amber-800 hover:bg-amber-100 transition cursor-pointer disabled:opacity-50"
                                                >
                                                    ↻
                                                </button>
                                                <button
                                                    type="button"
                                                    onClick={() => handleRejectDay(dateKey)}
                                                    title={t('calendar.draft.rejectDay')}
                                                    className="px-2 py-1 rounded-md text-xs font-semibold bg-white border border-red-200 text-red-600 hover:bg-red-50 transition cursor-pointer"
                                                >
                                                    ✕
                                                </button>
                                            </div>
                                        )}
                                    </div>

                                    {/* Meal type slots */}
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
                                                    className="p-3 flex flex-col gap-2 min-h-[104px]"
                                                >
                                                    <div className="flex items-center justify-between gap-1">
                                                        <span className="text-[11px] font-bold uppercase tracking-wide text-gray-500">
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
                                                                className="p-1 rounded text-gray-400 hover:text-emerald-700 hover:bg-emerald-50 transition cursor-pointer"
                                                            >
                                                                <DiceIcon />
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
                                                                className="text-base font-bold px-2 py-0.5 rounded text-gray-400 hover:text-emerald-700 hover:bg-emerald-50 transition cursor-pointer"
                                                            >
                                                                +
                                                            </button>
                                                        </div>
                                                    </div>

                                                    {/* Saved meals */}
                                                    {savedItems.map((item) => {
                                                        const eaten = isScheduledMealEaten(item);
                                                        const isPrep =
                                                            isScheduledMealPrepDay(item) ||
                                                            Boolean(item.batchId);

                                                        return (
                                                            <div
                                                                key={item.id}
                                                                className={`p-2.5 rounded-lg border text-sm flex flex-col gap-1 ${
                                                                    eaten
                                                                        ? 'bg-gray-50 border-gray-200 opacity-60 hover:opacity-100 transition-opacity'
                                                                        : 'bg-gray-50 border-gray-200'
                                                                }`}
                                                            >
                                                                <div
                                                                    className={`font-semibold leading-tight flex items-start justify-between gap-1 ${
                                                                        eaten ? 'text-gray-500' : 'text-gray-800'
                                                                    }`}
                                                                >
                                                                    <span className="break-words">
                                                                        {item.scheduledTime && (
                                                                            <span
                                                                                title={t(
                                                                                    'calendar.slot.timeOptional'
                                                                                )}
                                                                                className="mr-1.5 px-1.5 py-0.5 rounded bg-sky-100 text-sky-800 text-xs font-semibold tabular-nums"
                                                                            >
                                                                                {item.scheduledTime.slice(
                                                                                    0,
                                                                                    5
                                                                                )}
                                                                            </span>
                                                                        )}
                                                                        {isPrep && (
                                                                            <span
                                                                                title="Meal Prep"
                                                                                className="mr-1 inline-block align-[-2px] text-gray-500"
                                                                            >
                                                                                <PotIcon className="w-3.5 h-3.5" />
                                                                            </span>
                                                                        )}
                                                                        {item.mealId ? (
                                                                            <button
                                                                                type="button"
                                                                                onClick={() => setDetailsItem(item)}
                                                                                title={t('entryIngredients.show')}
                                                                                className="text-left hover:text-emerald-700 hover:underline cursor-pointer"
                                                                            >
                                                                                {localizedName(item.name, item.nameEn, isEn)}
                                                                            </button>
                                                                        ) : (
                                                                            localizedName(item.name, item.nameEn, isEn)
                                                                        )}
                                                                    </span>
                                                                    {eaten && (
                                                                        <span
                                                                            title={t(
                                                                                'calendar.eaten.badge'
                                                                            )}
                                                                            className="text-[11px] px-1.5 py-0.5 rounded bg-gray-200 text-gray-600 shrink-0"
                                                                        >
                                                                            ✓
                                                                        </span>
                                                                    )}
                                                                </div>

                                                                <div className="text-xs text-gray-500">
                                                                    <strong className="text-emerald-700">
                                                                        {Math.round(item.calories)}{' '}
                                                                        kcal
                                                                    </strong>{' '}
                                                                    · {round1(item.servings)}{' '}
                                                                    {item.mealId
                                                                        ? t('units.portion')
                                                                        : item.unit || 'g'}
                                                                    {item.ingredientsChanged && (
                                                                        <span>
                                                                            {' '}
                                                                            ·{' '}
                                                                            <span className="text-emerald-700">
                                                                                {t('entryIngredients.changed')}
                                                                            </span>
                                                                        </span>
                                                                    )}
                                                                    {(item.othersServings ?? 0) > 0 && (
                                                                        <span>
                                                                            {' '}
                                                                            ·{' '}
                                                                            {t('calendar.prep.othersOnCard', {
                                                                                count: round1(
                                                                                    item.othersServings ?? 0
                                                                                ),
                                                                            })}
                                                                        </span>
                                                                    )}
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

                                                                <div className="flex flex-wrap items-center gap-x-2.5 gap-y-1 pt-0.5 text-xs">
                                                                    {/* A meal moved to the diary can only be moved back */}
                                                                    {!eaten && (
                                                                        <>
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
                                                                                        replaceScheduledTime:
                                                                                        item.scheduledTime,
                                                                                    })
                                                                                }
                                                                                className="text-gray-500 hover:text-emerald-700 cursor-pointer"
                                                                            >
                                                                                {t('calendar.slot.swap')}
                                                                            </button>
                                                                        </>
                                                                    )}
                                                                    <button
                                                                        type="button"
                                                                        disabled={markingIds.includes(item.id)}
                                                                        onClick={() =>
                                                                            handleToggleEaten(item)
                                                                        }
                                                                        className={`cursor-pointer disabled:opacity-50 ${
                                                                            eaten
                                                                                ? 'text-gray-500 hover:text-gray-800'
                                                                                : 'text-emerald-700 hover:underline'
                                                                        }`}
                                                                    >
                                                                        {eaten
                                                                            ? t('calendar.eaten.undo')
                                                                            : `→ ${t('calendar.eaten.mark')}`}
                                                                    </button>
                                                                    {!eaten && (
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
                                                                    )}
                                                                </div>
                                                            </div>
                                                        );
                                                    })}

                                                    {/* Generated slot draft */}
                                                    {draftSlot && (
                                                        <div className="p-2.5 rounded-lg border-2 border-dashed border-amber-400 bg-amber-50/50 text-sm flex flex-col gap-1">
                                                            <div className="flex items-start justify-between gap-1">
                                                                <span className="font-semibold text-gray-800 leading-tight">
                                                                    {localizedName(
                                                                        draftSlot.mealName,
                                                                        draftSlot.mealNameEn,
                                                                        isEn
                                                                    )}
                                                                </span>
                                                                <span className="text-[11px] px-1.5 py-0.5 rounded bg-amber-200/80 text-amber-900 font-semibold shrink-0">
                                                                    {t('calendar.draft.badge')}
                                                                </span>
                                                            </div>

                                                            <div className="text-xs text-gray-600">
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
                                                                <span className="text-[11px] px-1.5 py-0.5 rounded bg-amber-100 text-amber-800 font-semibold w-fit">
                                                                    Zero Waste:{' '}
                                                                    {draftSlot.expiringSoonIngredients.join(
                                                                        ', '
                                                                    )}
                                                                </span>
                                                            )}

                                                            <div className="flex items-center gap-2.5 pt-0.5 text-xs">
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

                                    {/* Day summary footer: planned totals, then what is already in the diary */}
                                    <div className="px-3 py-3 bg-gray-50 border-t border-gray-200 text-sm flex flex-col gap-2">
                                        <div className="text-[11px] font-semibold uppercase tracking-wide text-gray-500">
                                            {t('calendar.footer.planned')}
                                        </div>
                                        <div className="flex items-baseline justify-between gap-2">
                                            <span
                                                className={`font-bold ${
                                                    isOverTarget(summary.calories, targetCalories)
                                                        ? 'text-red-600'
                                                        : 'text-gray-800'
                                                }`}
                                            >
                                                {summary.calories} kcal
                                            </span>
                                            {targetCalories > 0 && (
                                                <span className="text-xs text-gray-500">
                                                    {t('calendar.footer.ofTarget', {
                                                        target: Math.round(targetCalories),
                                                    })}
                                                </span>
                                            )}
                                        </div>

                                        {targetCalories > 0 && (
                                            <div className="w-full h-1.5 bg-gray-200 rounded-full overflow-hidden">
                                                <div
                                                    className={`h-full transition-all ${
                                                        isOverTarget(summary.calories, targetCalories)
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

                                        <div className="flex flex-col gap-1.5 mt-1">
                                            {(
                                                [
                                                    ['protein', summary.protein, profile?.targetProteinG ?? 0, 'bg-protein-500'],
                                                    ['fat', summary.fats, profile?.targetFatsG ?? 0, 'bg-fat-500'],
                                                    ['carbs', summary.carbs, profile?.targetCarbsG ?? 0, 'bg-carbs-500'],
                                                ] as const
                                            ).map(([key, value, target, barClass]) => {
                                                const over = isOverTarget(value, target);
                                                return (
                                                    <div key={key}>
                                                        <div
                                                            className={`flex justify-between gap-2 text-xs mb-0.5 ${
                                                                over ? 'text-red-600 font-semibold' : 'text-gray-600'
                                                            }`}
                                                        >
                                                            <span className="truncate">{t(`diary.${key}`)}</span>
                                                            <span className="whitespace-nowrap">
                                                                {value}
                                                                {target > 0 ? ` / ${Math.round(target)}` : ''} g
                                                            </span>
                                                        </div>
                                                        {target > 0 && (
                                                            <div className="w-full h-1 bg-gray-200 rounded-full overflow-hidden">
                                                                <div
                                                                    className={`h-full transition-all ${
                                                                        over ? 'bg-red-500' : barClass
                                                                    }`}
                                                                    style={{
                                                                        width: `${progressPercent(value, target)}%`,
                                                                    }}
                                                                />
                                                            </div>
                                                        )}
                                                    </div>
                                                );
                                            })}
                                        </div>

                                        {/* Always rendered so every day footer has the same height */}
                                        <div className="border-t border-gray-200 pt-2 mt-1">
                                            <div className="text-[11px] font-semibold uppercase tracking-wide text-gray-500">
                                                {t('calendar.footer.inDiary')}
                                            </div>
                                            <div className="flex items-baseline justify-between gap-2 mt-1">
                                                <span className="font-semibold text-gray-800">
                                                    {summary.eatenCalories} kcal
                                                </span>
                                                {targetCalories > 0 && (
                                                    <span
                                                        className={`text-xs ${
                                                            targetCalories - summary.eatenCalories < 0
                                                                ? 'text-red-600 font-semibold'
                                                                : 'text-gray-500'
                                                        }`}
                                                    >
                                                        {t('calendar.footer.remaining', {
                                                            value: Math.round(
                                                                targetCalories - summary.eatenCalories
                                                            ),
                                                        })}
                                                    </span>
                                                )}
                                            </div>
                                        </div>
                                    </div>
                                </div>
                            );
                        })}
                    </div>
                </div>
            )}

            {/* Modals */}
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

            {consumePrompt && (
                <PantryConsumeModal
                    preview={consumePrompt.preview}
                    busy={consumeBusy}
                    onCancel={() => setConsumePrompt(null)}
                    onSkip={handleConsumeSkip}
                    onConfirm={handleConsumeConfirm}
                />
            )}

            {detailsItem && (
                <MealDetailsModal
                    entry={detailsItem}
                    subtitle={`${new Intl.DateTimeFormat(locale, {
                        weekday: 'long',
                        day: 'numeric',
                        month: 'long',
                    }).format(new Date(`${detailsItem.scheduledDate}T00:00:00`))} · ${t(`mealTypes.${detailsItem.mealType}`)}`}
                    onEdit={
                        isScheduledMealEaten(detailsItem)
                            ? undefined
                            : () => {
                                setSlotModal({
                                    date: detailsItem.scheduledDate,
                                    mealType: detailsItem.mealType,
                                    initialTab: 'edit',
                                    editingScheduled: detailsItem,
                                });
                                setDetailsItem(null);
                            }
                    }
                    onClose={() => setDetailsItem(null)}
                />
            )}

            {slotModal && (
                <ScheduleSlotModal
                    date={slotModal.date}
                    mealType={slotModal.mealType}
                    initialTab={slotModal.initialTab}
                    editingScheduled={slotModal.editingScheduled}
                    replaceScheduledMealId={slotModal.replaceScheduledMealId}
                    replaceScheduledTime={slotModal.replaceScheduledTime}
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
