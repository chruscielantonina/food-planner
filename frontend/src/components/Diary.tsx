import { useState, useEffect, useMemo } from 'react';
import { Link } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import {
    addDiaryEntry,
    deleteDiaryEntry,
    getDiaryEntries,
    updateDiaryEntryQuantity,
} from '../api/diaryStub';
import AddEntryModal from './AddEntryModal';
import type {
    DiaryEntry,
    DietProfileSummary,
    MealType,
    UserExclusion,
} from '../types/diary';

const ALL_MEAL_TYPES: MealType[] = [
    'BREAKFAST',
    'SECOND_BREAKFAST',
    'LUNCH',
    'SNACK',
    'DINNER',
];

const MEAL_LABELS: Record<MealType, string> = {
    BREAKFAST: 'Śniadanie',
    SECOND_BREAKFAST: 'Drugie śniadanie',
    LUNCH: 'Obiad',
    SNACK: 'Przekąska',
    DINNER: 'Kolacja',
};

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

function formatDateHeading(date: Date): string {
    const todayKey = toDateKey(new Date());
    const yesterdayKey = toDateKey(addDays(new Date(), -1));
    const tomorrowKey = toDateKey(addDays(new Date(), 1));
    const currentKey = toDateKey(date);

    const formatted = new Intl.DateTimeFormat('pl-PL', {
        day: 'numeric',
        month: 'long',
    }).format(date);

    if (currentKey === todayKey) return `Dziś, ${formatted}`;
    if (currentKey === yesterdayKey) return `Wczoraj, ${formatted}`;
    if (currentKey === tomorrowKey) return `Jutro, ${formatted}`;
    return formatted;
}

export default function Diary() {
    const [selectedDate, setSelectedDate] = useState<Date>(() => new Date());
    const [entries, setEntries] = useState<DiaryEntry[]>([]);
    const [profile, setProfile] = useState<DietProfileSummary | null>(null);
    const [profileLoaded, setProfileLoaded] = useState(false);
    const [exclusions, setExclusions] = useState<UserExclusion[]>([]);

    const [expandedSections, setExpandedSections] = useState<Record<string, boolean>>({
        BREAKFAST: true,
    });
    const [modalMealType, setModalMealType] = useState<MealType | null>(null);

    const [editingEntryId, setEditingEntryId] = useState<string | null>(null);
    const [editingQuantity, setEditingQuantity] = useState('');

    const dateKey = toDateKey(selectedDate);
    const isToday = dateKey === toDateKey(new Date());

    useEffect(() => {
        const fetchUserContext = async () => {
            try {
                const response = await axiosClient.get<DietProfileSummary>('/profile/me');
                setProfile(response.data);
            } catch {
                setProfile(null);
            } finally {
                setProfileLoaded(true);
            }

            try {
                const response = await axiosClient.get<UserExclusion[]>('/exclusions');
                setExclusions(response.data);
            } catch {
                setExclusions([]);
            }
        };

        fetchUserContext();
    }, []);

    useEffect(() => {
        const loadEntries = async () => {
            const data = await getDiaryEntries(dateKey);
            setEntries(data);
            setEditingEntryId(null);
        };
        loadEntries();
    }, [dateKey]);

    const visibleMealTypes = useMemo(() => {
        if (profile?.preferredMealTypes && profile.preferredMealTypes.length > 0) {
            return ALL_MEAL_TYPES.filter((type) => profile.preferredMealTypes.includes(type));
        }
        return ALL_MEAL_TYPES;
    }, [profile]);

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

    const toggleSection = (mealType: MealType) => {
        setExpandedSections((prev) => ({
            ...prev,
            [mealType]: !prev[mealType],
        }));
    };

    const handleAddEntry = async (entry: Omit<DiaryEntry, 'id'>) => {
        const created = await addDiaryEntry(dateKey, entry);
        setEntries((prev) => [...prev, created]);
        setExpandedSections((prev) => ({ ...prev, [entry.mealType]: true }));
        setModalMealType(null);
    };

    const startEdit = (entry: DiaryEntry) => {
        setEditingEntryId(entry.id);
        setEditingQuantity(String(entry.quantity));
    };

    const saveEdit = async (entryId: string) => {
        const qty = parseFloat(editingQuantity);
        if (Number.isNaN(qty) || qty <= 0) return;
        const updated = await updateDiaryEntryQuantity(dateKey, entryId, qty);
        setEntries(updated);
        setEditingEntryId(null);
    };

    const handleDelete = async (entryId: string) => {
        const updated = await deleteDiaryEntry(dateKey, entryId);
        setEntries(updated);
    };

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
        <div className="max-w-3xl mx-auto pb-44 flex flex-col gap-4">
            <div className="bg-white rounded-xl shadow-sm border border-gray-200 px-4 py-3 flex flex-wrap items-center justify-between gap-3">
                <div className="flex items-center gap-2">
                    <button
                        type="button"
                        onClick={() => setSelectedDate((d) => addDays(d, -1))}
                        className="w-9 h-9 rounded-lg border border-gray-200 hover:bg-gray-100 flex items-center justify-center font-bold text-gray-700 transition"
                        aria-label="Poprzedni dzień"
                    >
                        ◀
                    </button>

                    <span className="text-lg font-bold text-gray-800 min-w-44 text-center">
            {formatDateHeading(selectedDate)}
          </span>

                    <button
                        type="button"
                        onClick={() => setSelectedDate((d) => addDays(d, 1))}
                        className="w-9 h-9 rounded-lg border border-gray-200 hover:bg-gray-100 flex items-center justify-center font-bold text-gray-700 transition"
                        aria-label="Następny dzień"
                    >
                        ▶
                    </button>
                </div>

                <div className="flex items-center gap-2">
                    {!isToday && (
                        <button
                            type="button"
                            onClick={() => setSelectedDate(new Date())}
                            className="px-3 py-1.5 rounded-lg text-sm font-semibold text-emerald-700 bg-emerald-50 hover:bg-emerald-100 transition"
                        >
                            Dziś
                        </button>
                    )}
                    <input
                        type="date"
                        value={dateKey}
                        onChange={(e) => handleDateInputChange(e.target.value)}
                        className="border border-gray-200 rounded-lg px-2.5 py-1.5 text-sm text-gray-700 focus:outline-none focus:border-emerald-500"
                    />
                </div>
            </div>

            <div className="flex flex-col gap-3">
                {visibleMealTypes.map((mealType) => {
                    const sectionEntries = entries.filter((e) => e.mealType === mealType);
                    const sectionCalories = sectionEntries.reduce((sum, e) => sum + e.calories, 0);
                    const isOpen = Boolean(expandedSections[mealType]);

                    return (
                        <div
                            key={mealType}
                            className="bg-white rounded-xl shadow-sm border border-gray-200 overflow-hidden"
                        >
                            <button
                                type="button"
                                onClick={() => toggleSection(mealType)}
                                className="w-full px-5 py-4 flex items-center justify-between hover:bg-gray-50 transition"
                            >
                                <div className="flex items-center gap-3">
                                    <span className="text-xs text-gray-400">{isOpen ? '▼' : '▶'}</span>
                                    <span className="font-bold text-gray-800">{MEAL_LABELS[mealType]}</span>
                                    {sectionEntries.length > 0 && (
                                        <span className="text-xs text-gray-400">({sectionEntries.length})</span>
                                    )}
                                </div>
                                <span className="font-bold text-emerald-700">{sectionCalories} kcal</span>
                            </button>

                            {isOpen && (
                                <div className="border-t border-gray-100 px-5 py-3 flex flex-col gap-2">
                                    {sectionEntries.length === 0 ? (
                                        <p className="text-sm text-gray-400 py-1">Brak wpisów.</p>
                                    ) : (
                                        sectionEntries.map((entry) => (
                                            <div
                                                key={entry.id}
                                                className="flex items-center justify-between gap-3 py-2 border-b border-gray-100 last:border-b-0"
                                            >
                                                <div className="min-w-0">
                                                    <div className="font-medium text-gray-800 truncate">{entry.name}</div>
                                                    {editingEntryId === entry.id ? (
                                                        <div className="flex items-center gap-2 mt-1">
                                                            <input
                                                                type="number"
                                                                step={entry.unit === 'porcja' ? '0.5' : '1'}
                                                                min={entry.unit === 'porcja' ? '0.1' : '1'}
                                                                value={editingQuantity}
                                                                onChange={(e) => setEditingQuantity(e.target.value)}
                                                                className="w-24 border border-gray-300 rounded px-2 py-1 text-xs focus:outline-none focus:border-emerald-500"
                                                            />
                                                            <span className="text-xs text-gray-500">{entry.unit}</span>
                                                            <button
                                                                type="button"
                                                                onClick={() => saveEdit(entry.id)}
                                                                className="text-xs bg-emerald-600 text-white px-2.5 py-1 rounded hover:bg-emerald-700"
                                                            >
                                                                Zapisz
                                                            </button>
                                                            <button
                                                                type="button"
                                                                onClick={() => setEditingEntryId(null)}
                                                                className="text-xs bg-gray-200 text-gray-700 px-2.5 py-1 rounded hover:bg-gray-300"
                                                            >
                                                                Anuluj
                                                            </button>
                                                        </div>
                                                    ) : (
                                                        <div className="text-xs text-gray-500">
                                                            {entry.quantity} {entry.unit} · B {entry.protein}g · T {entry.fat}g ·
                                                            W {entry.carbs}g
                                                        </div>
                                                    )}
                                                </div>

                                                <div className="flex items-center gap-3 shrink-0">
                          <span className="text-sm font-semibold text-gray-700">
                            {entry.calories} kcal
                          </span>
                                                    <button
                                                        type="button"
                                                        onClick={() => startEdit(entry)}
                                                        className="text-gray-400 hover:text-emerald-600 transition text-sm"
                                                        title="Edytuj ilość"
                                                    >
                                                        ✎
                                                    </button>
                                                    <button
                                                        type="button"
                                                        onClick={() => handleDelete(entry.id)}
                                                        className="text-gray-400 hover:text-red-600 transition text-sm"
                                                        title="Usuń wpis"
                                                    >
                                                        🗑
                                                    </button>
                                                </div>
                                            </div>
                                        ))
                                    )}

                                    <div className="pt-2">
                                        <button
                                            type="button"
                                            onClick={() => setModalMealType(mealType)}
                                            className="text-sm font-semibold text-emerald-700 bg-emerald-50 hover:bg-emerald-100 px-3.5 py-1.5 rounded-lg transition"
                                        >
                                            + Dodaj
                                        </button>
                                    </div>
                                </div>
                            )}
                        </div>
                    );
                })}
            </div>

            {profileLoaded && (
                <div className="fixed bottom-0 inset-x-0 z-30 bg-white border-t border-gray-200 shadow-lg">
                    <div className="max-w-3xl mx-auto px-5 py-3.5">
                        {profile && profile.calories > 0 ? (
                            <div className="flex flex-col gap-2.5">
                                <div className="flex items-center justify-between text-sm">
                                    <div className="font-bold text-gray-800">
                                        {totals.calories} / {profile.calories} kcal
                                    </div>
                                    <div
                                        className={`font-semibold ${
                                            totals.calories > profile.calories ? 'text-red-600' : 'text-emerald-700'
                                        }`}
                                    >
                                        {totals.calories > profile.calories
                                            ? `przekroczono o ${totals.calories - profile.calories} kcal`
                                            : `zostało ${profile.calories - totals.calories} kcal`}
                                    </div>
                                </div>

                                <div className="w-full h-2.5 bg-gray-200 rounded-full overflow-hidden">
                                    <div
                                        className={`h-full transition-all ${
                                            totals.calories > profile.calories ? 'bg-red-500' : 'bg-emerald-600'
                                        }`}
                                        style={{ width: `${progressPercent(totals.calories, profile.calories)}%` }}
                                    />
                                </div>

                                <div className="grid grid-cols-3 gap-4 pt-1">
                                    <div>
                                        <div className="flex justify-between text-xs text-gray-600 mb-1">
                                            <span className="font-semibold">Białko</span>
                                            <span>
                        {Math.round(totals.protein)}/{profile.protein}g
                      </span>
                                        </div>
                                        <div className="w-full h-1.5 bg-gray-200 rounded-full overflow-hidden">
                                            <div
                                                className="h-full bg-blue-500 transition-all"
                                                style={{ width: `${progressPercent(totals.protein, profile.protein)}%` }}
                                            />
                                        </div>
                                    </div>

                                    <div>
                                        <div className="flex justify-between text-xs text-gray-600 mb-1">
                                            <span className="font-semibold">Tłuszcze</span>
                                            <span>
                        {Math.round(totals.fat)}/{profile.fat}g
                      </span>
                                        </div>
                                        <div className="w-full h-1.5 bg-gray-200 rounded-full overflow-hidden">
                                            <div
                                                className="h-full bg-amber-500 transition-all"
                                                style={{ width: `${progressPercent(totals.fat, profile.fat)}%` }}
                                            />
                                        </div>
                                    </div>

                                    <div>
                                        <div className="flex justify-between text-xs text-gray-600 mb-1">
                                            <span className="font-semibold">Węgle</span>
                                            <span>
                        {Math.round(totals.carbs)}/{profile.carbs}g
                      </span>
                                        </div>
                                        <div className="w-full h-1.5 bg-gray-200 rounded-full overflow-hidden">
                                            <div
                                                className="h-full bg-emerald-500 transition-all"
                                                style={{ width: `${progressPercent(totals.carbs, profile.carbs)}%` }}
                                            />
                                        </div>
                                    </div>
                                </div>
                            </div>
                        ) : (
                            <div className="flex flex-wrap items-center justify-between gap-3 py-1">
                                <div>
                                    <p className="font-bold text-gray-800 text-sm">
                                        Uzupełnij profil, żeby zobaczyć swoje cele
                                    </p>
                                    <p className="text-xs text-gray-500">
                                        Zjedzono dziś: {totals.calories} kcal (B {Math.round(totals.protein)}g · T{' '}
                                        {Math.round(totals.fat)}g · W {Math.round(totals.carbs)}g)
                                    </p>
                                </div>
                                <Link
                                    to="/profile"
                                    className="bg-emerald-600 text-white text-sm font-bold px-4 py-2 rounded-lg hover:bg-emerald-700 transition"
                                >
                                    Uzupełnij profil
                                </Link>
                            </div>
                        )}
                    </div>
                </div>
            )}

            {modalMealType && (
                <AddEntryModal
                    mealType={modalMealType}
                    mealLabel={MEAL_LABELS[modalMealType]}
                    exclusions={exclusions}
                    onClose={() => setModalMealType(null)}
                    onAdd={handleAddEntry}
                />
            )}
        </div>
    );
}