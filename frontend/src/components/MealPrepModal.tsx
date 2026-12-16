import { useState, useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import { getBackendErrorMessage } from '../api/errors';
import type { MealType } from '../types/diary';
import type { Meal } from '../types/meal';
import type { MealPrepBatchResponse, MealPrepRequest } from '../types/calendar';
import { localizedName } from '../utils/localizedName';
import { PotIcon } from './Icons';

interface MealPrepModalProps {
    initialDate: string;
    activeBatches: MealPrepBatchResponse[];
    onClose: () => void;
    onChanged: () => void;
}

const ALL_MEAL_TYPES: MealType[] = [
    'BREAKFAST',
    'SECOND_BREAKFAST',
    'LUNCH',
    'SNACK',
    'DINNER',
];

interface DraftPrepSlot {
    scheduledDate: string;
    mealType: MealType;
    servings: string;
}

function addDaysToKey(dateKey: string, delta: number): string {
    const [y, m, d] = dateKey.split('-').map(Number);
    const date = new Date(y, m - 1, d);
    date.setDate(date.getDate() + delta);
    return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(
        date.getDate()
    ).padStart(2, '0')}`;
}

function round1(val: number): number {
    return Math.round(val * 10) / 10;
}

export default function MealPrepModal({
                                          initialDate,
                                          activeBatches,
                                          onClose,
                                          onChanged,
                                      }: MealPrepModalProps) {
    const { t, i18n } = useTranslation();
    const isEn = i18n.language.startsWith('en');

    const [tab, setTab] = useState<'create' | 'active'>(
        activeBatches.length > 0 ? 'active' : 'create'
    );
    const [meals, setMeals] = useState<Meal[]>([]);
    const [loadingMeals, setLoadingMeals] = useState(true);

    const [selectedMealId, setSelectedMealId] = useState('');
    const [cookedDate, setCookedDate] = useState(initialDate);
    const [totalServings, setTotalServings] = useState('4');
    const [defaultMealType, setDefaultMealType] = useState<MealType>('LUNCH');
    const [slots, setSlots] = useState<DraftPrepSlot[]>([
        { scheduledDate: initialDate, mealType: 'LUNCH', servings: '1' },
        { scheduledDate: addDaysToKey(initialDate, 1), mealType: 'LUNCH', servings: '1' },
    ]);

    const [saving, setSaving] = useState(false);
    const [error, setError] = useState('');

    useEffect(() => {
        const loadMeals = async () => {
            try {
                const res = await axiosClient.get<Meal[]>('/meals');
                setMeals(res.data);
                if (res.data.length > 0) {
                    setSelectedMealId(res.data[0].id);
                }
            } catch {
                setError(t('calendar.slot.catalogLoadError'));
            } finally {
                setLoadingMeals(false);
            }
        };
        loadMeals();
    }, [t]);

    const handleSplitAcrossDays = (daysCount: number, servingsPerSlot: number) => {
        const next: DraftPrepSlot[] = [];
        for (let i = 0; i < daysCount; i++) {
            next.push({
                scheduledDate: addDaysToKey(cookedDate, i),
                mealType: defaultMealType,
                servings: String(servingsPerSlot),
            });
        }
        setSlots(next);
    };

    const handleAddSlot = () => {
        const lastDate = slots.length > 0 ? slots[slots.length - 1].scheduledDate : cookedDate;
        setSlots((prev) => [
            ...prev,
            {
                scheduledDate: addDaysToKey(lastDate, 1),
                mealType: defaultMealType,
                servings: '1',
            },
        ]);
    };

    const updateSlot = (index: number, patch: Partial<DraftPrepSlot>) => {
        setSlots((prev) =>
            prev.map((slot, idx) => (idx === index ? { ...slot, ...patch } : slot))
        );
    };

    const removeSlot = (index: number) => {
        setSlots((prev) => prev.filter((_, idx) => idx !== index));
    };

    const assignedSum = slots.reduce((sum, s) => {
        const v = parseFloat(s.servings);
        return sum + (Number.isFinite(v) && v > 0 ? v : 0);
    }, 0);

    const parsedTotal = parseFloat(totalServings) || 0;

    const handleCreate = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');

        if (!selectedMealId) {
            setError(t('calendar.prep.selectMeal'));
            return;
        }
        if (parsedTotal <= 0) {
            setError(t('calendar.invalidServings'));
            return;
        }
        if (assignedSum > parsedTotal + 0.001) {
            setError(t('calendar.prep.exceedsTotal'));
            return;
        }

        const payload: MealPrepRequest = {
            mealId: selectedMealId,
            cookedDate,
            totalServings: parsedTotal,
            scheduleSlots: slots
                .filter((s) => parseFloat(s.servings) > 0)
                .map((s) => ({
                    scheduledDate: s.scheduledDate,
                    mealType: s.mealType,
                    servings: parseFloat(s.servings),
                })),
        };

        setSaving(true);
        try {
            await axiosClient.post('/meal-prep', payload);
            onChanged();
            onClose();
        } catch (err) {
            const backendMsg = getBackendErrorMessage(err);
            if (backendMsg) {
                setError(backendMsg);
            } else {
                setError(t('calendar.prep.createError'));
            }
        } finally {
            setSaving(false);
        }
    };

    const handleDeleteBatch = async (batchId: string, deleteScheduledMeals: boolean) => {
        setError('');
        try {
            await axiosClient.delete(`/meal-prep/${batchId}`, {
                params: { deleteScheduledMeals },
            });
            onChanged();
        } catch {
            setError(t('calendar.prep.deleteError'));
        }
    };

    return (
        <div
            onClick={onClose}
            className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4"
        >
            <div
                onClick={(e) => e.stopPropagation()}
                className="bg-white rounded-xl shadow-xl w-full max-w-xl max-h-[90vh] flex flex-col overflow-hidden"
            >
                <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
                    <h3 className="text-xl font-bold text-emerald-600 flex items-center gap-2">
                        <PotIcon className="w-5 h-5" />
                        {t('calendar.prep.title')}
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

                <div className="px-6 pt-4">
                    <div className="grid grid-cols-2 gap-2 bg-gray-100 p-1 rounded-lg">
                        <button
                            type="button"
                            onClick={() => setTab('create')}
                            className={`py-2 rounded-md text-sm font-semibold transition cursor-pointer ${
                                tab === 'create'
                                    ? 'bg-white text-emerald-700 shadow-sm'
                                    : 'text-gray-600 hover:text-gray-800'
                            }`}
                        >
                            + {t('calendar.prep.tabCreate')}
                        </button>
                        <button
                            type="button"
                            onClick={() => setTab('active')}
                            className={`py-2 rounded-md text-sm font-semibold transition cursor-pointer ${
                                tab === 'active'
                                    ? 'bg-white text-emerald-700 shadow-sm'
                                    : 'text-gray-600 hover:text-gray-800'
                            }`}
                        >
                            {t('calendar.prep.tabActive')} ({activeBatches.length})
                        </button>
                    </div>
                </div>

                <div className="px-6 py-5 overflow-y-auto flex-1 flex flex-col gap-4">
                    {error && (
                        <p className="text-red-600 text-sm bg-red-50 border border-red-200 rounded p-2.5">
                            {error}
                        </p>
                    )}

                    {tab === 'create' ? (
                        <form onSubmit={handleCreate} className="flex flex-col gap-4">
                            <label className="block">
                                <span className="block text-xs font-bold text-gray-600 uppercase tracking-wide mb-1">
                                    {t('calendar.prep.mealLabel')}
                                </span>
                                <select
                                    value={selectedMealId}
                                    onChange={(e) => setSelectedMealId(e.target.value)}
                                    disabled={loadingMeals}
                                    className="w-full border border-gray-300 bg-white p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                    required
                                >
                                    {meals.map((m) => (
                                        <option key={m.id} value={m.id}>
                                            {localizedName(m.name, m.nameEn, isEn)}
                                        </option>
                                    ))}
                                </select>
                            </label>

                            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                                <label className="block">
                                    <span className="block text-xs font-bold text-gray-600 mb-1">
                                        {t('calendar.prep.cookedDate')}
                                    </span>
                                    <input
                                        type="date"
                                        value={cookedDate}
                                        onChange={(e) => setCookedDate(e.target.value)}
                                        className="w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                        required
                                    />
                                </label>
                                <label className="block">
                                    <span className="block text-xs font-bold text-gray-600 mb-1">
                                        {t('calendar.prep.totalServings')}
                                    </span>
                                    <input
                                        type="number"
                                        step="any"
                                        min="0.5"
                                        value={totalServings}
                                        onChange={(e) => setTotalServings(e.target.value)}
                                        className="w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                        required
                                    />
                                </label>
                                <label className="block">
                                    <span className="block text-xs font-bold text-gray-600 mb-1">
                                        {t('calendar.slot.mealTypeLabel')}
                                    </span>
                                    <select
                                        value={defaultMealType}
                                        onChange={(e) =>
                                            setDefaultMealType(e.target.value as MealType)
                                        }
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

                            {/* Quick split across days or for several people */}
                            <div className="flex flex-wrap gap-2">
                                <button
                                    type="button"
                                    onClick={() =>
                                        handleSplitAcrossDays(Math.max(1, Math.floor(parsedTotal)), 1)
                                    }
                                    className="px-3 py-1.5 rounded-lg text-xs font-semibold bg-emerald-50 text-emerald-700 hover:bg-emerald-100 transition cursor-pointer"
                                >
                                    {t('calendar.prep.splitConsecutive', {
                                        days: Math.max(1, Math.floor(parsedTotal)),
                                    })}
                                </button>
                                <button
                                    type="button"
                                    onClick={() => handleSplitAcrossDays(1, Math.max(1, parsedTotal))}
                                    className="px-3 py-1.5 rounded-lg text-xs font-semibold bg-gray-100 text-gray-700 hover:bg-gray-200 transition cursor-pointer"
                                >
                                    {t('calendar.prep.allOneDay')}
                                </button>
                            </div>

                            {/* List of scheduled servings */}
                            <div className="flex flex-col gap-2">
                                <div className="flex items-center justify-between">
                                    <span className="text-xs font-bold text-gray-600 uppercase tracking-wide">
                                        {t('calendar.prep.scheduleDistribution')} (
                                        {round1(assignedSum)} / {round1(parsedTotal)})
                                    </span>
                                    <button
                                        type="button"
                                        onClick={handleAddSlot}
                                        className="text-xs font-semibold text-emerald-700 hover:underline cursor-pointer"
                                    >
                                        + {t('calendar.prep.addSlot')}
                                    </button>
                                </div>

                                {slots.length === 0 ? (
                                    <p className="text-xs text-gray-400 italic">
                                        {t('calendar.prep.noSlotsHint')}
                                    </p>
                                ) : (
                                    <div className="flex flex-col gap-2">
                                        {slots.map((slot, idx) => (
                                            <div
                                                key={idx}
                                                className="grid grid-cols-[1fr_72px_auto] sm:grid-cols-[1fr_1fr_72px_auto] gap-2 items-center pb-2 sm:pb-0 border-b border-gray-100 sm:border-0 last:border-0 last:pb-0"
                                            >
                                                <input
                                                    type="date"
                                                    value={slot.scheduledDate}
                                                    onChange={(e) =>
                                                        updateSlot(idx, {
                                                            scheduledDate: e.target.value,
                                                        })
                                                    }
                                                    className="col-span-3 sm:col-span-1 border border-gray-300 p-1.5 rounded text-xs"
                                                    required
                                                />
                                                <select
                                                    value={slot.mealType}
                                                    onChange={(e) =>
                                                        updateSlot(idx, {
                                                            mealType: e.target.value as MealType,
                                                        })
                                                    }
                                                    className="border border-gray-300 bg-white p-1.5 rounded text-xs"
                                                >
                                                    {ALL_MEAL_TYPES.map((mt) => (
                                                        <option key={mt} value={mt}>
                                                            {t(`mealTypes.${mt}`)}
                                                        </option>
                                                    ))}
                                                </select>
                                                <input
                                                    type="number"
                                                    step="any"
                                                    min="0.1"
                                                    value={slot.servings}
                                                    onChange={(e) =>
                                                        updateSlot(idx, { servings: e.target.value })
                                                    }
                                                    className="border border-gray-300 p-1.5 rounded text-xs text-right"
                                                    required
                                                />
                                                <button
                                                    type="button"
                                                    onClick={() => removeSlot(idx)}
                                                    className="text-red-500 hover:text-red-700 text-sm px-1 cursor-pointer"
                                                    aria-label={t('common.cancel')}
                                                >
                                                    ×
                                                </button>
                                            </div>
                                        ))}
                                    </div>
                                )}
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
                                    disabled={saving}
                                    className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition disabled:opacity-50 cursor-pointer"
                                >
                                    {t('calendar.prep.createSubmit')}
                                </button>
                            </div>
                        </form>
                    ) : activeBatches.length === 0 ? (
                        <p className="text-sm text-gray-500 text-center py-8">
                            {t('calendar.prep.noActive')}
                        </p>
                    ) : (
                        <div className="flex flex-col gap-3">
                            {activeBatches.map((batch) => (
                                <div
                                    key={batch.id}
                                    className="p-3.5 border border-gray-200 rounded-lg flex flex-col gap-2"
                                >
                                    <div className="flex items-start justify-between gap-2">
                                        <div>
                                            <div className="font-semibold text-gray-800">
                                                {localizedName(batch.mealName, batch.mealNameEn, isEn)}
                                            </div>
                                            <div className="text-xs text-gray-500">
                                                {t('calendar.prep.cookedOn')}: {batch.cookedDate} ·{' '}
                                                {Math.round(batch.caloriesPerServing)} kcal /{' '}
                                                {t('units.portion')}
                                            </div>
                                        </div>
                                        <span className="text-xs px-2.5 py-0.5 rounded-full bg-emerald-100 text-emerald-800 font-semibold">
                                            {t('calendar.prep.remainingShort', {
                                                rem: round1(batch.remainingServings),
                                                total: round1(batch.totalServings),
                                            })}
                                        </span>
                                    </div>

                                    <div className="flex justify-end gap-3 text-xs pt-1 border-t border-gray-100">
                                        <button
                                            type="button"
                                            onClick={() => handleDeleteBatch(batch.id, false)}
                                            className="text-gray-600 hover:underline cursor-pointer"
                                        >
                                            {t('calendar.prep.deleteKeepMeals')}
                                        </button>
                                        <button
                                            type="button"
                                            onClick={() => handleDeleteBatch(batch.id, true)}
                                            className="text-red-600 hover:underline font-semibold cursor-pointer"
                                        >
                                            {t('calendar.prep.deleteWithMeals')}
                                        </button>
                                    </div>
                                </div>
                            ))}
                        </div>
                    )}
                </div>
            </div>
        </div>
    );
}
