import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import TagSelector from './TagSelector';

interface ProfileResponse {
    id?: string;
    gender: string;
    dieteticGoal: string;
    heightCm: number;
    weightKg: number;
    activityLevel: string;
    trainingQuantity: string;
    preferredMealTypes: string[];
    targetCalories?: number;
    targetProteinG?: number;
    targetFatsG?: number;
    targetCarbsG?: number;
}

interface UserExclusionResponse {
    id: string;
    userId: string;
    ingredientId: string | null;
    ingredientName: string | null;
    tagId: string | null;
    tagName: string | null;
}

type EditSection =
    | 'setup'
    | 'gender'
    | 'height'
    | 'weight'
    | 'goal'
    | 'activity'
    | 'training'
    | 'meals'
    | 'exclusions'
    | null;

const GENDER_LABELS: Record<string, string> = {
    FEMALE: 'Kobieta',
    MALE: 'Mężczyzna',
};

const GOAL_LABELS: Record<string, string> = {
    LOSE_WEIGHT: 'Redukcja',
    MAINTAIN: 'Utrzymanie wagi',
    GAIN_WEIGHT: 'Budowa masy',
};

const ACTIVITY_LABELS: Record<string, string> = {
    SEDENTARY: 'Siedzący',
    LIGHT: 'Lekki',
    MODERATE: 'Umiarkowany',
    HIGH: 'Wysoki',
    VERY_HIGH: 'Bardzo wysoki',
};

const TRAINING_LABELS: Record<string, string> = {
    NONE: 'Brak',
    ONE_TO_TWO: '1 - 2 razy w tygodniu',
    THREE_TO_FOUR: '3 - 4 razy w tygodniu',
    FIVE_PLUS: '5 i więcej razy w tygodniu',
};

const AVAILABLE_MEALS = [
    { value: 'BREAKFAST', label: 'Śniadanie' },
    { value: 'SECOND_BREAKFAST', label: 'Drugie śniadanie' },
    { value: 'LUNCH', label: 'Obiad' },
    { value: 'SNACK', label: 'Przekąska' },
    { value: 'DINNER', label: 'Kolacja' },
];

export default function DieteticProfile() {
    const [gender, setGender] = useState('FEMALE');
    const [dieteticGoal, setDieteticGoal] = useState('MAINTAIN');
    const [heightCm, setHeightCm] = useState('');
    const [weightKg, setWeightKg] = useState('');
    const [activityLevel, setActivityLevel] = useState('SEDENTARY');
    const [trainingQuantity, setTrainingQuantity] = useState('NONE');
    const [preferredMealTypes, setPreferredMealTypes] = useState<string[]>([
        'BREAKFAST',
        'LUNCH',
        'DINNER',
    ]);

    const [profileResult, setProfileResult] = useState<ProfileResponse | null>(null);
    const [hasProfile, setHasProfile] = useState(false);
    const [loading, setLoading] = useState(true);
    const [loadError, setLoadError] = useState('');

    const [activeModal, setActiveModal] = useState<EditSection>(null);
    const [formGender, setFormGender] = useState('FEMALE');
    const [formGoal, setFormGoal] = useState('MAINTAIN');
    const [formHeight, setFormHeight] = useState('');
    const [formWeight, setFormWeight] = useState('');
    const [formActivity, setFormActivity] = useState('SEDENTARY');
    const [formTraining, setFormTraining] = useState('NONE');
    const [formMeals, setFormMeals] = useState<string[]>([]);

    const [statusMsg, setStatusMsg] = useState('');
    const [modalError, setModalError] = useState('');

    const [tagExclusions, setTagExclusions] = useState<UserExclusionResponse[]>([]);
    const [exclusionError, setExclusionError] = useState('');
    const [exclusionStatus, setExclusionStatus] = useState('');

    useEffect(() => {
        const fetchProfile = async () => {
            try {
                const response = await axiosClient.get<ProfileResponse>('/profile/me');
                const data = response.data;

                setGender(data.gender);
                setDieteticGoal(data.dieteticGoal);
                setHeightCm(String(data.heightCm));
                setWeightKg(String(data.weightKg));
                setActivityLevel(data.activityLevel);
                setTrainingQuantity(data.trainingQuantity);
                setPreferredMealTypes(data.preferredMealTypes || []);

                setProfileResult(data);
                setHasProfile(true);
            } catch (err: any) {
                if (err.response && err.response.status !== 404) {
                    setLoadError('Nie udało się pobrać profilu dietetycznego.');
                }
            } finally {
                setLoading(false);
            }
        };

        const fetchExclusions = async () => {
            try {
                const response = await axiosClient.get<UserExclusionResponse[]>('/exclusions');
                setTagExclusions(response.data.filter((item) => item.tagId !== null));
            } catch {
                setExclusionError('Nie udało się pobrać wykluczeń.');
            }
        };

        fetchProfile();
        fetchExclusions();
    }, []);

    const openModal = (section: Exclude<EditSection, null>) => {
        setModalError('');
        setStatusMsg('');
        setExclusionError('');
        setExclusionStatus('');

        setFormGender(gender);
        setFormHeight(heightCm);
        setFormWeight(weightKg);
        setFormGoal(dieteticGoal);
        setFormActivity(activityLevel);
        setFormTraining(trainingQuantity);
        setFormMeals(preferredMealTypes);
        setActiveModal(section);
    };

    const persistProfile = async (
        nextValues: {
            gender: string;
            dieteticGoal: string;
            heightCm: string;
            weightKg: string;
            activityLevel: string;
            trainingQuantity: string;
            preferredMealTypes: string[];
        },
        successText: string
    ) => {
        setModalError('');
        setStatusMsg('');

        const parsedHeight = parseInt(nextValues.heightCm, 10);
        const parsedWeight = parseFloat(nextValues.weightKg);
        const hasRequiredNumbers =
            !Number.isNaN(parsedHeight) &&
            parsedHeight >= 100 &&
            parsedHeight <= 250 &&
            !Number.isNaN(parsedWeight) &&
            parsedWeight > 0;

        if (!hasProfile && !hasRequiredNumbers) {
            setGender(nextValues.gender);
            setDieteticGoal(nextValues.dieteticGoal);
            setHeightCm(nextValues.heightCm);
            setWeightKg(nextValues.weightKg);
            setActivityLevel(nextValues.activityLevel);
            setTrainingQuantity(nextValues.trainingQuantity);
            setPreferredMealTypes(nextValues.preferredMealTypes);
            setActiveModal(null);
            setStatusMsg('Zapisano. Uzupełnij jeszcze wzrost i wagę, aby obliczyć zapotrzebowanie.');
            return;
        }

        const payload = {
            gender: nextValues.gender,
            dieteticGoal: nextValues.dieteticGoal,
            heightCm: parsedHeight,
            weightKg: parsedWeight,
            activityLevel: nextValues.activityLevel,
            trainingQuantity: nextValues.trainingQuantity,
            preferredMealTypes: nextValues.preferredMealTypes,
        };

        try {
            const response = hasProfile
                ? await axiosClient.put<ProfileResponse>('/profile', payload)
                : await axiosClient.post<ProfileResponse>('/profile', payload);

            setGender(nextValues.gender);
            setDieteticGoal(nextValues.dieteticGoal);
            setHeightCm(nextValues.heightCm);
            setWeightKg(nextValues.weightKg);
            setActivityLevel(nextValues.activityLevel);
            setTrainingQuantity(nextValues.trainingQuantity);
            setPreferredMealTypes(nextValues.preferredMealTypes);

            setProfileResult(response.data);
            setHasProfile(true);
            setActiveModal(null);
            setStatusMsg(successText);
        } catch {
            setModalError('Nie udało się zapisać zmian. Sprawdź poprawność danych.');
        }
    };

    const handleFormMealToggle = (meal: string) => {
        setFormMeals((prev) =>
            prev.includes(meal) ? prev.filter((m) => m !== meal) : [...prev, meal]
        );
    };

    const selectedExcludedTagIds = tagExclusions
        .map((e) => e.tagId)
        .filter((id): id is string => id !== null);

    const handleExcludedTagsChange = async (newTagIds: string[]) => {
        setExclusionError('');
        setExclusionStatus('');

        const addedTagId = newTagIds.find((id) => !selectedExcludedTagIds.includes(id));
        const removedTagId = selectedExcludedTagIds.find((id) => !newTagIds.includes(id));

        if (addedTagId) {
            try {
                const response = await axiosClient.post<UserExclusionResponse>('/exclusions', {
                    tagId: addedTagId,
                });
                setTagExclusions((prev) => [...prev, response.data]);
                setExclusionStatus('Dodano wykluczenie.');
            } catch {
                setExclusionError('Nie udało się dodać wykluczenia.');
            }
        }

        if (removedTagId) {
            const target = tagExclusions.find((e) => e.tagId === removedTagId);
            if (!target) return;

            try {
                await axiosClient.delete(`/exclusions/${target.id}`);
                setTagExclusions((prev) => prev.filter((e) => e.id !== target.id));
                setExclusionStatus('Usunięto wykluczenie.');
            } catch {
                setExclusionError('Nie udało się usunąć wykluczenia.');
            }
        }
    };

    const formattedMeals =
        preferredMealTypes.length > 0
            ? AVAILABLE_MEALS.filter((m) => preferredMealTypes.includes(m.value))
                .map((m) => m.label)
                .join(', ')
            : 'Nie wybrano';

    const formattedTargets =
        profileResult && profileResult.targetCalories
            ? `${profileResult.targetCalories} kcal · B: ${profileResult.targetProteinG}g · T: ${profileResult.targetFatsG}g · W: ${profileResult.targetCarbsG}g`
            : 'Nie obliczono';

    const formattedExclusions =
        tagExclusions.length > 0
            ? tagExclusions.map((e) => e.tagName).filter(Boolean).join(', ')
            : 'Brak wykluczeń';

    return (
        <div className="max-w-2xl mx-auto mt-10 pb-12 flex flex-col gap-5">
            <Link
                to="/profile"
                className="inline-flex items-center gap-1.5 text-sm font-medium text-emerald-700 hover:text-emerald-900 w-fit"
            >
                ← Wróć do Mojego Profilu
            </Link>

            <h1 className="text-3xl font-bold text-gray-800">Profil dietetyczny</h1>

            {loadError && (
                <div className="bg-red-50 border border-red-200 text-red-700 text-sm font-medium px-4 py-3 rounded-xl">
                    {loadError}
                </div>
            )}

            {statusMsg && (
                <div className="bg-emerald-50 border border-emerald-200 text-emerald-700 text-sm font-medium px-4 py-3 rounded-xl">
                    {statusMsg}
                </div>
            )}

            {!loading && !hasProfile && (
                <div className="bg-white border border-emerald-200 rounded-2xl p-5 shadow-sm flex flex-wrap items-center justify-between gap-4">
                    <div>
                        <p className="text-base font-semibold text-gray-800">
                            Nie masz jeszcze uzupełnionego profilu dietetycznego
                        </p>
                        <p className="text-sm text-gray-500 mt-0.5">
                            Uzupełnij wszystkie parametry za jednym razem, aby wyliczyć kalorie i makroskładniki.
                        </p>
                    </div>
                    <button
                        type="button"
                        onClick={() => openModal('setup')}
                        className="bg-emerald-600 text-white text-sm font-bold px-4 py-2.5 rounded-xl hover:bg-emerald-700 transition cursor-pointer"
                    >
                        Uzupełnij profil
                    </button>
                </div>
            )}

            <div className="flex flex-col gap-1.5">
                <Link
                    to="/profile/targets"
                    className="w-full text-left bg-white border border-gray-200 rounded-t-2xl rounded-b-md px-5 py-4 hover:bg-gray-50 hover:border-emerald-400 transition flex items-center justify-between gap-4"
                >
                    <div className="flex items-center gap-4">
                        <svg
                            className="w-5 h-5 text-emerald-600 shrink-0"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth={1.8}
                            viewBox="0 0 24 24"
                        >
                            <path strokeLinecap="round" strokeLinejoin="round" d="M4 19h16M7 15v-4M12 15V7M17 15v-6" />
                        </svg>
                        <div>
                            <p className="text-sm font-semibold text-gray-800">Dzienne zapotrzebowanie i cele</p>
                            <p className="text-sm text-gray-500">
                                {loading ? 'Ładowanie...' : formattedTargets}
                            </p>
                        </div>
                    </div>
                    <span className="text-gray-400 text-lg">›</span>
                </Link>

                <button
                    type="button"
                    onClick={() => openModal('gender')}
                    disabled={loading}
                    className="w-full text-left bg-white border border-gray-200 rounded-md px-5 py-4 hover:bg-gray-50 hover:border-emerald-400 transition flex items-center justify-between gap-4 cursor-pointer disabled:opacity-60"
                >
                    <div className="flex items-center gap-4">
                        <svg
                            className="w-5 h-5 text-gray-500 shrink-0"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth={1.8}
                            viewBox="0 0 24 24"
                        >
                            <circle cx="12" cy="8" r="4" />
                            <path strokeLinecap="round" d="M5 20c1.4-3.5 4-5 7-5s5.6 1.5 7 5" />
                        </svg>
                        <div>
                            <p className="text-sm font-semibold text-gray-800">Płeć</p>
                            <p className="text-sm text-gray-500">
                                {loading ? 'Ładowanie...' : (GENDER_LABELS[gender] ?? gender)}
                            </p>
                        </div>
                    </div>
                    <span className="text-gray-400 text-lg">›</span>
                </button>

                <button
                    type="button"
                    onClick={() => openModal('height')}
                    disabled={loading}
                    className="w-full text-left bg-white border border-gray-200 rounded-md px-5 py-4 hover:bg-gray-50 hover:border-emerald-400 transition flex items-center justify-between gap-4 cursor-pointer disabled:opacity-60"
                >
                    <div className="flex items-center gap-4">
                        <svg
                            className="w-5 h-5 text-gray-500 shrink-0"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth={1.8}
                            viewBox="0 0 24 24"
                        >
                            <path strokeLinecap="round" strokeLinejoin="round" d="M8 3v18M8 6h4M8 10h2M8 14h4M8 18h2" />
                        </svg>
                        <div>
                            <p className="text-sm font-semibold text-gray-800">Wzrost</p>
                            <p className="text-sm text-gray-500">
                                {loading ? 'Ładowanie...' : heightCm ? `${heightCm} cm` : 'Nie ustawiono'}
                            </p>
                        </div>
                    </div>
                    <span className="text-gray-400 text-lg">›</span>
                </button>

                <button
                    type="button"
                    onClick={() => openModal('weight')}
                    disabled={loading}
                    className="w-full text-left bg-white border border-gray-200 rounded-md px-5 py-4 hover:bg-gray-50 hover:border-emerald-400 transition flex items-center justify-between gap-4 cursor-pointer disabled:opacity-60"
                >
                    <div className="flex items-center gap-4">
                        <svg
                            className="w-5 h-5 text-gray-500 shrink-0"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth={1.8}
                            viewBox="0 0 24 24"
                        >
                            <rect x="4" y="4" width="16" height="16" rx="3" />
                            <path strokeLinecap="round" d="M9 10a3 3 0 0 1 6 0l-3 3" />
                        </svg>
                        <div>
                            <p className="text-sm font-semibold text-gray-800">Waga</p>
                            <p className="text-sm text-gray-500">
                                {loading ? 'Ładowanie...' : weightKg ? `${weightKg} kg` : 'Nie ustawiono'}
                            </p>
                        </div>
                    </div>
                    <span className="text-gray-400 text-lg">›</span>
                </button>

                <button
                    type="button"
                    onClick={() => openModal('goal')}
                    disabled={loading}
                    className="w-full text-left bg-white border border-gray-200 rounded-md px-5 py-4 hover:bg-gray-50 hover:border-emerald-400 transition flex items-center justify-between gap-4 cursor-pointer disabled:opacity-60"
                >
                    <div className="flex items-center gap-4">
                        <svg
                            className="w-5 h-5 text-gray-500 shrink-0"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth={1.8}
                            viewBox="0 0 24 24"
                        >
                            <circle cx="12" cy="12" r="8" />
                            <circle cx="12" cy="12" r="4" />
                            <circle cx="12" cy="12" r="1" fill="currentColor" />
                        </svg>
                        <div>
                            <p className="text-sm font-semibold text-gray-800">Cel dietetyczny</p>
                            <p className="text-sm text-gray-500">
                                {loading ? 'Ładowanie...' : (GOAL_LABELS[dieteticGoal] ?? dieteticGoal)}
                            </p>
                        </div>
                    </div>
                    <span className="text-gray-400 text-lg">›</span>
                </button>

                <button
                    type="button"
                    onClick={() => openModal('activity')}
                    disabled={loading}
                    className="w-full text-left bg-white border border-gray-200 rounded-md px-5 py-4 hover:bg-gray-50 hover:border-emerald-400 transition flex items-center justify-between gap-4 cursor-pointer disabled:opacity-60"
                >
                    <div className="flex items-center gap-4">
                        <svg
                            className="w-5 h-5 text-gray-500 shrink-0"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth={1.8}
                            viewBox="0 0 24 24"
                        >
                            <path
                                strokeLinecap="round"
                                strokeLinejoin="round"
                                d="M13 3 4 14h7l-1 7 9-11h-7l1-7Z"
                            />
                        </svg>
                        <div>
                            <p className="text-sm font-semibold text-gray-800">Poziom aktywności</p>
                            <p className="text-sm text-gray-500">
                                {loading ? 'Ładowanie...' : (ACTIVITY_LABELS[activityLevel] ?? activityLevel)}
                            </p>
                        </div>
                    </div>
                    <span className="text-gray-400 text-lg">›</span>
                </button>

                <button
                    type="button"
                    onClick={() => openModal('training')}
                    disabled={loading}
                    className="w-full text-left bg-white border border-gray-200 rounded-md px-5 py-4 hover:bg-gray-50 hover:border-emerald-400 transition flex items-center justify-between gap-4 cursor-pointer disabled:opacity-60"
                >
                    <div className="flex items-center gap-4">
                        <svg
                            className="w-5 h-5 text-gray-500 shrink-0"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth={1.8}
                            viewBox="0 0 24 24"
                        >
                            <rect x="3" y="5" width="18" height="16" rx="2" />
                            <path strokeLinecap="round" d="M8 3v4M16 3v4M3 10h18" />
                        </svg>
                        <div>
                            <p className="text-sm font-semibold text-gray-800">Ilość treningów</p>
                            <p className="text-sm text-gray-500">
                                {loading
                                    ? 'Ładowanie...'
                                    : (TRAINING_LABELS[trainingQuantity] ?? trainingQuantity)}
                            </p>
                        </div>
                    </div>
                    <span className="text-gray-400 text-lg">›</span>
                </button>

                <button
                    type="button"
                    onClick={() => openModal('meals')}
                    disabled={loading}
                    className="w-full text-left bg-white border border-gray-200 rounded-md px-5 py-4 hover:bg-gray-50 hover:border-emerald-400 transition flex items-center justify-between gap-4 cursor-pointer disabled:opacity-60"
                >
                    <div className="flex items-center gap-4">
                        <svg
                            className="w-5 h-5 text-gray-500 shrink-0"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth={1.8}
                            viewBox="0 0 24 24"
                        >
                            <path strokeLinecap="round" d="M7 4v16M4 4v5a3 3 0 0 0 6 0V4M17 4v16M17 4c2.5 0 3 2.5 3 5h-3" />
                        </svg>
                        <div>
                            <p className="text-sm font-semibold text-gray-800">Preferowane posiłki</p>
                            <p className="text-sm text-gray-500">
                                {loading ? 'Ładowanie...' : formattedMeals}
                            </p>
                        </div>
                    </div>
                    <span className="text-gray-400 text-lg">›</span>
                </button>

                <button
                    type="button"
                    onClick={() => openModal('exclusions')}
                    className="w-full text-left bg-white border border-gray-200 rounded-t-md rounded-b-2xl px-5 py-4 hover:bg-gray-50 hover:border-red-300 transition flex items-center justify-between gap-4 cursor-pointer"
                >
                    <div className="flex items-center gap-4">
                        <svg
                            className="w-5 h-5 text-red-500 shrink-0"
                            fill="none"
                            stroke="currentColor"
                            strokeWidth={1.8}
                            viewBox="0 0 24 24"
                        >
                            <circle cx="12" cy="12" r="9" />
                            <path strokeLinecap="round" d="M6.5 6.5l11 11" />
                        </svg>
                        <div>
                            <p className="text-sm font-semibold text-gray-800">Twarde wykluczenia dietetyczne</p>
                            <p className="text-sm text-gray-500">{formattedExclusions}</p>
                        </div>
                    </div>
                    <span className="text-gray-400 text-lg">›</span>
                </button>
            </div>

            {activeModal === 'setup' && (
                <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
                    <div className="bg-white rounded-2xl shadow-xl w-full max-w-lg max-h-[90vh] flex flex-col overflow-hidden">
                        <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
                            <h2 className="text-lg font-bold text-gray-800">Uzupełnij profil dietetyczny</h2>
                            <button
                                type="button"
                                onClick={() => setActiveModal(null)}
                                className="text-gray-400 hover:text-gray-700 text-xl leading-none px-1 cursor-pointer"
                            >
                                ×
                            </button>
                        </div>

                        <form
                            onSubmit={(e) => {
                                e.preventDefault();
                                persistProfile(
                                    {
                                        gender: formGender,
                                        dieteticGoal: formGoal,
                                        heightCm: formHeight,
                                        weightKg: formWeight,
                                        activityLevel: formActivity,
                                        trainingQuantity: formTraining,
                                        preferredMealTypes: formMeals,
                                    },
                                    'Profil dietetyczny został utworzony.'
                                );
                            }}
                            className="p-6 overflow-y-auto flex flex-col gap-4"
                        >
                            <label>
                                <span className="block text-gray-700 text-sm font-semibold mb-1">Płeć</span>
                                <select
                                    value={formGender}
                                    onChange={(e) => setFormGender(e.target.value)}
                                    className="w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                >
                                    <option value="FEMALE">Kobieta</option>
                                    <option value="MALE">Mężczyzna</option>
                                </select>
                            </label>

                            <div className="grid grid-cols-2 gap-3">
                                <label>
                                    <span className="block text-gray-700 text-sm font-semibold mb-1">Wzrost (cm)</span>
                                    <input
                                        type="number"
                                        min="100"
                                        max="250"
                                        value={formHeight}
                                        onChange={(e) => setFormHeight(e.target.value)}
                                        className="w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                        required
                                    />
                                </label>

                                <label>
                                    <span className="block text-gray-700 text-sm font-semibold mb-1">Waga (kg)</span>
                                    <input
                                        type="number"
                                        step="0.1"
                                        min="1"
                                        value={formWeight}
                                        onChange={(e) => setFormWeight(e.target.value)}
                                        className="w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                        required
                                    />
                                </label>
                            </div>

                            <label>
                <span className="block text-gray-700 text-sm font-semibold mb-1">
                  Cel dietetyczny
                </span>
                                <select
                                    value={formGoal}
                                    onChange={(e) => setFormGoal(e.target.value)}
                                    className="w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                >
                                    <option value="LOSE_WEIGHT">Redukcja</option>
                                    <option value="MAINTAIN">Utrzymanie wagi</option>
                                    <option value="GAIN_WEIGHT">Budowa masy</option>
                                </select>
                            </label>

                            <label>
                <span className="block text-gray-700 text-sm font-semibold mb-1">
                  Poziom aktywności
                </span>
                                <select
                                    value={formActivity}
                                    onChange={(e) => setFormActivity(e.target.value)}
                                    className="w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                >
                                    <option value="SEDENTARY">Siedzący</option>
                                    <option value="LIGHT">Lekki</option>
                                    <option value="MODERATE">Umiarkowany</option>
                                    <option value="HIGH">Wysoki</option>
                                    <option value="VERY_HIGH">Bardzo wysoki</option>
                                </select>
                            </label>

                            <label>
                <span className="block text-gray-700 text-sm font-semibold mb-1">
                  Ilość treningów (w tygodniu)
                </span>
                                <select
                                    value={formTraining}
                                    onChange={(e) => setFormTraining(e.target.value)}
                                    className="w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                >
                                    <option value="NONE">Brak</option>
                                    <option value="ONE_TO_TWO">1 - 2 razy</option>
                                    <option value="THREE_TO_FOUR">3 - 4 razy</option>
                                    <option value="FIVE_PLUS">5 i więcej razy</option>
                                </select>
                            </label>

                            <div>
                <span className="block text-gray-700 text-sm font-semibold mb-2">
                  Preferowane posiłki
                </span>
                                <div className="flex flex-wrap gap-3">
                                    {AVAILABLE_MEALS.map((meal) => (
                                        <label key={meal.value} className="flex items-center gap-2 cursor-pointer">
                                            <input
                                                type="checkbox"
                                                checked={formMeals.includes(meal.value)}
                                                onChange={() => handleFormMealToggle(meal.value)}
                                                className="accent-emerald-600 w-4 h-4"
                                            />
                                            <span className="text-sm text-gray-700">{meal.label}</span>
                                        </label>
                                    ))}
                                </div>
                            </div>

                            <div className="pt-2 border-t border-gray-100 flex flex-col gap-2">
                                <TagSelector
                                    selectedTagIds={selectedExcludedTagIds}
                                    onChange={handleExcludedTagsChange}
                                    label="Twarde wykluczenia dietetyczne (opcjonalnie)"
                                    variant="danger"
                                />
                                {exclusionError && <p className="text-red-500 text-xs">{exclusionError}</p>}
                                {exclusionStatus && (
                                    <p className="text-emerald-600 text-xs font-semibold">{exclusionStatus}</p>
                                )}
                            </div>

                            {modalError && <p className="text-red-500 text-sm">{modalError}</p>}

                            <div className="flex justify-end gap-2 pt-2">
                                <button
                                    type="button"
                                    onClick={() => setActiveModal(null)}
                                    className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-100 hover:bg-gray-200 transition cursor-pointer"
                                >
                                    Anuluj
                                </button>
                                <button
                                    type="submit"
                                    className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer"
                                >
                                    Zapisz i oblicz
                                </button>
                            </div>
                        </form>
                    </div>
                </div>
            )}

            {activeModal === 'gender' && (
                <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
                    <div className="bg-white rounded-2xl shadow-xl w-full max-w-md overflow-hidden">
                        <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
                            <h2 className="text-lg font-bold text-gray-800">Edytuj płeć</h2>
                            <button
                                type="button"
                                onClick={() => setActiveModal(null)}
                                className="text-gray-400 hover:text-gray-700 text-xl leading-none px-1 cursor-pointer"
                            >
                                ×
                            </button>
                        </div>

                        <form
                            onSubmit={(e) => {
                                e.preventDefault();
                                persistProfile(
                                    {
                                        gender: formGender,
                                        dieteticGoal,
                                        heightCm,
                                        weightKg,
                                        activityLevel,
                                        trainingQuantity,
                                        preferredMealTypes,
                                    },
                                    'Płeć została zaktualizowana.'
                                );
                            }}
                            className="p-6 flex flex-col gap-4"
                        >
                            <label>
                                <span className="block text-gray-700 text-sm font-semibold mb-1">Płeć</span>
                                <select
                                    value={formGender}
                                    onChange={(e) => setFormGender(e.target.value)}
                                    className="w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                >
                                    <option value="FEMALE">Kobieta</option>
                                    <option value="MALE">Mężczyzna</option>
                                </select>
                            </label>

                            {modalError && <p className="text-red-500 text-sm">{modalError}</p>}

                            <div className="flex justify-end gap-2 pt-2">
                                <button
                                    type="button"
                                    onClick={() => setActiveModal(null)}
                                    className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-100 hover:bg-gray-200 transition cursor-pointer"
                                >
                                    Anuluj
                                </button>
                                <button
                                    type="submit"
                                    className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer"
                                >
                                    Zapisz
                                </button>
                            </div>
                        </form>
                    </div>
                </div>
            )}

            {activeModal === 'height' && (
                <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
                    <div className="bg-white rounded-2xl shadow-xl w-full max-w-md overflow-hidden">
                        <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
                            <h2 className="text-lg font-bold text-gray-800">Edytuj wzrost</h2>
                            <button
                                type="button"
                                onClick={() => setActiveModal(null)}
                                className="text-gray-400 hover:text-gray-700 text-xl leading-none px-1 cursor-pointer"
                            >
                                ×
                            </button>
                        </div>

                        <form
                            onSubmit={(e) => {
                                e.preventDefault();
                                persistProfile(
                                    {
                                        gender,
                                        dieteticGoal,
                                        heightCm: formHeight,
                                        weightKg,
                                        activityLevel,
                                        trainingQuantity,
                                        preferredMealTypes,
                                    },
                                    'Wzrost został zaktualizowany.'
                                );
                            }}
                            className="p-6 flex flex-col gap-4"
                        >
                            <label>
                                <span className="block text-gray-700 text-sm font-semibold mb-1">Wzrost (cm)</span>
                                <input
                                    type="number"
                                    min="100"
                                    max="250"
                                    value={formHeight}
                                    onChange={(e) => setFormHeight(e.target.value)}
                                    className="w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                    required
                                />
                            </label>

                            {modalError && <p className="text-red-500 text-sm">{modalError}</p>}

                            <div className="flex justify-end gap-2 pt-2">
                                <button
                                    type="button"
                                    onClick={() => setActiveModal(null)}
                                    className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-100 hover:bg-gray-200 transition cursor-pointer"
                                >
                                    Anuluj
                                </button>
                                <button
                                    type="submit"
                                    className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer"
                                >
                                    Zapisz
                                </button>
                            </div>
                        </form>
                    </div>
                </div>
            )}

            {activeModal === 'weight' && (
                <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
                    <div className="bg-white rounded-2xl shadow-xl w-full max-w-md overflow-hidden">
                        <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
                            <h2 className="text-lg font-bold text-gray-800">Edytuj wagę</h2>
                            <button
                                type="button"
                                onClick={() => setActiveModal(null)}
                                className="text-gray-400 hover:text-gray-700 text-xl leading-none px-1 cursor-pointer"
                            >
                                ×
                            </button>
                        </div>

                        <form
                            onSubmit={(e) => {
                                e.preventDefault();
                                persistProfile(
                                    {
                                        gender,
                                        dieteticGoal,
                                        heightCm,
                                        weightKg: formWeight,
                                        activityLevel,
                                        trainingQuantity,
                                        preferredMealTypes,
                                    },
                                    'Waga została zaktualizowana.'
                                );
                            }}
                            className="p-6 flex flex-col gap-4"
                        >
                            <label>
                                <span className="block text-gray-700 text-sm font-semibold mb-1">Waga (kg)</span>
                                <input
                                    type="number"
                                    step="0.1"
                                    min="1"
                                    value={formWeight}
                                    onChange={(e) => setFormWeight(e.target.value)}
                                    className="w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                    required
                                />
                            </label>

                            {modalError && <p className="text-red-500 text-sm">{modalError}</p>}

                            <div className="flex justify-end gap-2 pt-2">
                                <button
                                    type="button"
                                    onClick={() => setActiveModal(null)}
                                    className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-100 hover:bg-gray-200 transition cursor-pointer"
                                >
                                    Anuluj
                                </button>
                                <button
                                    type="submit"
                                    className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer"
                                >
                                    Zapisz
                                </button>
                            </div>
                        </form>
                    </div>
                </div>
            )}

            {activeModal === 'goal' && (
                <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
                    <div className="bg-white rounded-2xl shadow-xl w-full max-w-md overflow-hidden">
                        <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
                            <h2 className="text-lg font-bold text-gray-800">Edytuj cel dietetyczny</h2>
                            <button
                                type="button"
                                onClick={() => setActiveModal(null)}
                                className="text-gray-400 hover:text-gray-700 text-xl leading-none px-1 cursor-pointer"
                            >
                                ×
                            </button>
                        </div>

                        <form
                            onSubmit={(e) => {
                                e.preventDefault();
                                persistProfile(
                                    {
                                        gender,
                                        dieteticGoal: formGoal,
                                        heightCm,
                                        weightKg,
                                        activityLevel,
                                        trainingQuantity,
                                        preferredMealTypes,
                                    },
                                    'Cel dietetyczny został zaktualizowany.'
                                );
                            }}
                            className="p-6 flex flex-col gap-4"
                        >
                            <label>
                <span className="block text-gray-700 text-sm font-semibold mb-1">
                  Cel dietetyczny
                </span>
                                <select
                                    value={formGoal}
                                    onChange={(e) => setFormGoal(e.target.value)}
                                    className="w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                >
                                    <option value="LOSE_WEIGHT">Redukcja</option>
                                    <option value="MAINTAIN">Utrzymanie wagi</option>
                                    <option value="GAIN_WEIGHT">Budowa masy</option>
                                </select>
                            </label>

                            {modalError && <p className="text-red-500 text-sm">{modalError}</p>}

                            <div className="flex justify-end gap-2 pt-2">
                                <button
                                    type="button"
                                    onClick={() => setActiveModal(null)}
                                    className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-100 hover:bg-gray-200 transition cursor-pointer"
                                >
                                    Anuluj
                                </button>
                                <button
                                    type="submit"
                                    className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer"
                                >
                                    Zapisz
                                </button>
                            </div>
                        </form>
                    </div>
                </div>
            )}

            {activeModal === 'activity' && (
                <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
                    <div className="bg-white rounded-2xl shadow-xl w-full max-w-md overflow-hidden">
                        <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
                            <h2 className="text-lg font-bold text-gray-800">Edytuj poziom aktywności</h2>
                            <button
                                type="button"
                                onClick={() => setActiveModal(null)}
                                className="text-gray-400 hover:text-gray-700 text-xl leading-none px-1 cursor-pointer"
                            >
                                ×
                            </button>
                        </div>

                        <form
                            onSubmit={(e) => {
                                e.preventDefault();
                                persistProfile(
                                    {
                                        gender,
                                        dieteticGoal,
                                        heightCm,
                                        weightKg,
                                        activityLevel: formActivity,
                                        trainingQuantity,
                                        preferredMealTypes,
                                    },
                                    'Poziom aktywności został zaktualizowany.'
                                );
                            }}
                            className="p-6 flex flex-col gap-4"
                        >
                            <label>
                <span className="block text-gray-700 text-sm font-semibold mb-1">
                  Poziom aktywności
                </span>
                                <select
                                    value={formActivity}
                                    onChange={(e) => setFormActivity(e.target.value)}
                                    className="w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                >
                                    <option value="SEDENTARY">Siedzący</option>
                                    <option value="LIGHT">Lekki</option>
                                    <option value="MODERATE">Umiarkowany</option>
                                    <option value="HIGH">Wysoki</option>
                                    <option value="VERY_HIGH">Bardzo wysoki</option>
                                </select>
                            </label>

                            {modalError && <p className="text-red-500 text-sm">{modalError}</p>}

                            <div className="flex justify-end gap-2 pt-2">
                                <button
                                    type="button"
                                    onClick={() => setActiveModal(null)}
                                    className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-100 hover:bg-gray-200 transition cursor-pointer"
                                >
                                    Anuluj
                                </button>
                                <button
                                    type="submit"
                                    className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer"
                                >
                                    Zapisz
                                </button>
                            </div>
                        </form>
                    </div>
                </div>
            )}

            {activeModal === 'training' && (
                <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
                    <div className="bg-white rounded-2xl shadow-xl w-full max-w-md overflow-hidden">
                        <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
                            <h2 className="text-lg font-bold text-gray-800">Edytuj ilość treningów</h2>
                            <button
                                type="button"
                                onClick={() => setActiveModal(null)}
                                className="text-gray-400 hover:text-gray-700 text-xl leading-none px-1 cursor-pointer"
                            >
                                ×
                            </button>
                        </div>

                        <form
                            onSubmit={(e) => {
                                e.preventDefault();
                                persistProfile(
                                    {
                                        gender,
                                        dieteticGoal,
                                        heightCm,
                                        weightKg,
                                        activityLevel,
                                        trainingQuantity: formTraining,
                                        preferredMealTypes,
                                    },
                                    'Ilość treningów została zaktualizowana.'
                                );
                            }}
                            className="p-6 flex flex-col gap-4"
                        >
                            <label>
                <span className="block text-gray-700 text-sm font-semibold mb-1">
                  Ilość treningów (w tygodniu)
                </span>
                                <select
                                    value={formTraining}
                                    onChange={(e) => setFormTraining(e.target.value)}
                                    className="w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                >
                                    <option value="NONE">Brak</option>
                                    <option value="ONE_TO_TWO">1 - 2 razy</option>
                                    <option value="THREE_TO_FOUR">3 - 4 razy</option>
                                    <option value="FIVE_PLUS">5 i więcej razy</option>
                                </select>
                            </label>

                            {modalError && <p className="text-red-500 text-sm">{modalError}</p>}

                            <div className="flex justify-end gap-2 pt-2">
                                <button
                                    type="button"
                                    onClick={() => setActiveModal(null)}
                                    className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-100 hover:bg-gray-200 transition cursor-pointer"
                                >
                                    Anuluj
                                </button>
                                <button
                                    type="submit"
                                    className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer"
                                >
                                    Zapisz
                                </button>
                            </div>
                        </form>
                    </div>
                </div>
            )}

            {activeModal === 'meals' && (
                <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
                    <div className="bg-white rounded-2xl shadow-xl w-full max-w-md overflow-hidden">
                        <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
                            <h2 className="text-lg font-bold text-gray-800">Edytuj preferowane posiłki</h2>
                            <button
                                type="button"
                                onClick={() => setActiveModal(null)}
                                className="text-gray-400 hover:text-gray-700 text-xl leading-none px-1 cursor-pointer"
                            >
                                ×
                            </button>
                        </div>

                        <form
                            onSubmit={(e) => {
                                e.preventDefault();
                                persistProfile(
                                    {
                                        gender,
                                        dieteticGoal,
                                        heightCm,
                                        weightKg,
                                        activityLevel,
                                        trainingQuantity,
                                        preferredMealTypes: formMeals,
                                    },
                                    'Preferowane posiłki zostały zaktualizowane.'
                                );
                            }}
                            className="p-6 flex flex-col gap-4"
                        >
                            <div className="flex flex-col gap-2.5">
                                {AVAILABLE_MEALS.map((meal) => (
                                    <label
                                        key={meal.value}
                                        className="flex items-center gap-3 p-2.5 border border-gray-200 rounded-lg hover:bg-gray-50 cursor-pointer"
                                    >
                                        <input
                                            type="checkbox"
                                            checked={formMeals.includes(meal.value)}
                                            onChange={() => handleFormMealToggle(meal.value)}
                                            className="accent-emerald-600 w-4 h-4"
                                        />
                                        <span className="text-sm font-medium text-gray-800">{meal.label}</span>
                                    </label>
                                ))}
                            </div>

                            {modalError && <p className="text-red-500 text-sm">{modalError}</p>}

                            <div className="flex justify-end gap-2 pt-2">
                                <button
                                    type="button"
                                    onClick={() => setActiveModal(null)}
                                    className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-100 hover:bg-gray-200 transition cursor-pointer"
                                >
                                    Anuluj
                                </button>
                                <button
                                    type="submit"
                                    className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer"
                                >
                                    Zapisz
                                </button>
                            </div>
                        </form>
                    </div>
                </div>
            )}

            {activeModal === 'exclusions' && (
                <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
                    <div className="bg-white rounded-2xl shadow-xl w-full max-w-lg max-h-[85vh] flex flex-col overflow-hidden">
                        <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
                            <h2 className="text-lg font-bold text-gray-800">Twarde wykluczenia dietetyczne</h2>
                            <button
                                type="button"
                                onClick={() => setActiveModal(null)}
                                className="text-gray-400 hover:text-gray-700 text-xl leading-none px-1 cursor-pointer"
                            >
                                ×
                            </button>
                        </div>

                        <div className="p-6 overflow-y-auto flex flex-col gap-4">
                            <p className="text-sm text-gray-600">
                                Kliknij tag, aby dodać go do wykluczeń lub usunąć z listy. Zmiany zapisują się
                                automatycznie.
                            </p>

                            <TagSelector
                                selectedTagIds={selectedExcludedTagIds}
                                onChange={handleExcludedTagsChange}
                                label="Wykluczone tagi"
                                variant="danger"
                            />

                            {exclusionError && <p className="text-red-500 text-sm">{exclusionError}</p>}
                            {exclusionStatus && (
                                <p className="text-emerald-600 text-sm font-semibold">{exclusionStatus}</p>
                            )}

                            <div className="flex justify-end pt-2">
                                <button
                                    type="button"
                                    onClick={() => setActiveModal(null)}
                                    className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer"
                                >
                                    Gotowe
                                </button>
                            </div>
                        </div>
                    </div>
                </div>
            )}
        </div>
    );
}