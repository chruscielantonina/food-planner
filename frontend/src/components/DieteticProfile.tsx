import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import axiosClient from '../api/axiosClient';
import TagSelector from './TagSelector';

interface ProfileResponse {
    id?: number;
    calories?: number;
    protein?: number;
    fat?: number;
    carbs?: number;
}

interface UserExclusionResponse {
    id: string;
    userId: string;
    ingredientId: string | null;
    ingredientName: string | null;
    tagId: string | null;
    tagName: string | null;
}

export default function DietProfile() {
    const [gender, setGender] = useState('FEMALE');
    const [dieteticGoal, setDieteticGoal] = useState('MAINTAIN');
    const [heightCm, setHeightCm] = useState('');
    const [weightKg, setWeightKg] = useState('');
    const [activityLevel, setActivityLevel] = useState('SEDENTARY');
    const [trainingQuantity, setTrainingQuantity] = useState('NONE');
    const [preferredMealTypes, setPreferredMealTypes] = useState<string[]>([]);

    const [profileResult, setProfileResult] = useState<ProfileResponse | null>(null);
    const [isUpdating, setIsUpdating] = useState(false);
    const [error, setError] = useState('');
    const [successMsg, setSuccessMsg] = useState('');

    const [tagExclusions, setTagExclusions] = useState<UserExclusionResponse[]>([]);
    const [exclusionError, setExclusionError] = useState('');
    const [exclusionStatus, setExclusionStatus] = useState('');

    useEffect(() => {
        const fetchProfile = async () => {
            try {
                const response = await axiosClient.get('/profile/me');
                const data = response.data;

                setGender(data.gender);
                setDieteticGoal(data.dieteticGoal);
                setHeightCm(String(data.heightCm));
                setWeightKg(String(data.weightKg));
                setActivityLevel(data.activityLevel);
                setTrainingQuantity(data.trainingQuantity);
                setPreferredMealTypes(data.preferredMealTypes || []);

                setProfileResult(data);
                setIsUpdating(true);
            } catch (err: any) {
                if (err.response?.status !== 404) {
                    setError('Nie udało się pobrać profilu.');
                }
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

    const handleMealToggle = (meal: string) => {
        setPreferredMealTypes((prev) =>
            prev.includes(meal) ? prev.filter((m) => m !== meal) : [...prev, meal]
        );
    };

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        setSuccessMsg('');

        const payload = {
            gender,
            dieteticGoal,
            heightCm: parseInt(heightCm, 10),
            weightKg: parseFloat(weightKg),
            activityLevel,
            trainingQuantity,
            preferredMealTypes,
        };

        try {
            let response;
            if (isUpdating) {
                response = await axiosClient.put('/profile', payload);
                setSuccessMsg('Profil zaktualizowany!');
            } else {
                response = await axiosClient.post('/profile', payload);
                setSuccessMsg('Profil utworzony!');
                setIsUpdating(true);
            }
            setProfileResult(response.data);
        } catch {
            setError('Wystąpił błąd podczas zapisywania profilu. Sprawdź poprawność danych.');
        }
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

    const availableMeals = [
        { value: 'BREAKFAST', label: 'Śniadanie' },
        { value: 'SECOND_BREAKFAST', label: 'Drugie śniadanie' },
        { value: 'LUNCH', label: 'Obiad' },
        { value: 'SNACK', label: 'Przekąska' },
        { value: 'DINNER', label: 'Kolacja' },
    ];

    return (
        <div className="max-w-5xl mx-auto mt-10 flex flex-col gap-8">
            <Link
                to="/profile"
                className="inline-flex items-center gap-1.5 text-sm font-medium text-emerald-700 hover:text-emerald-900 w-fit"
            >
                ← Wróć do Mojego Profilu
            </Link>

            <div className="p-6 bg-white rounded-lg shadow-md flex flex-col md:flex-row gap-8">
                <div className="flex-1">
                    <h2 className="text-2xl font-bold text-emerald-600 mb-6">Mój Profil Dietetyczny</h2>
                    <form onSubmit={handleSubmit} className="flex flex-col gap-4">
                        <div className="flex gap-4">
                            <label className="flex-1">
                                <span className="block text-gray-700 text-sm font-bold mb-1">Płeć</span>
                                <select
                                    value={gender}
                                    onChange={(e) => setGender(e.target.value)}
                                    className="w-full border p-2 rounded"
                                >
                                    <option value="FEMALE">Kobieta</option>
                                    <option value="MALE">Mężczyzna</option>
                                </select>
                            </label>
                        </div>

                        <div className="flex gap-4">
                            <label className="flex-1">
                                <span className="block text-gray-700 text-sm font-bold mb-1">Wzrost (cm)</span>
                                <input
                                    type="number"
                                    min="100"
                                    max="250"
                                    value={heightCm}
                                    onChange={(e) => setHeightCm(e.target.value)}
                                    className="w-full border p-2 rounded"
                                    required
                                />
                            </label>
                            <label className="flex-1">
                                <span className="block text-gray-700 text-sm font-bold mb-1">Waga (kg)</span>
                                <input
                                    type="number"
                                    step="0.1"
                                    min="1"
                                    value={weightKg}
                                    onChange={(e) => setWeightKg(e.target.value)}
                                    className="w-full border p-2 rounded"
                                    required
                                />
                            </label>
                        </div>

                        <label>
                            <span className="block text-gray-700 text-sm font-bold mb-1">Cel dietetyczny</span>
                            <select
                                value={dieteticGoal}
                                onChange={(e) => setDieteticGoal(e.target.value)}
                                className="w-full border p-2 rounded"
                            >
                                <option value="LOSE_WEIGHT">Redukcja</option>
                                <option value="MAINTAIN">Utrzymanie wagi</option>
                                <option value="GAIN_WEIGHT">Budowa masy</option>
                            </select>
                        </label>

                        <label>
                            <span className="block text-gray-700 text-sm font-bold mb-1">Poziom aktywności</span>
                            <select
                                value={activityLevel}
                                onChange={(e) => setActivityLevel(e.target.value)}
                                className="w-full border p-2 rounded"
                            >
                                <option value="SEDENTARY">Siedzący</option>
                                <option value="LIGHT">Lekki</option>
                                <option value="MODERATE">Umiarkowany</option>
                                <option value="HIGH">Wysoki</option>
                                <option value="VERY_HIGH">Bardzo wysoki</option>
                            </select>
                        </label>

                        <label>
                            <span className="block text-gray-700 text-sm font-bold mb-1">
                                Ilość treningów (w tygodniu)
                            </span>
                            <select
                                value={trainingQuantity}
                                onChange={(e) => setTrainingQuantity(e.target.value)}
                                className="w-full border p-2 rounded"
                            >
                                <option value="NONE">Brak</option>
                                <option value="ONE_TO_TWO">1 - 2 razy</option>
                                <option value="THREE_TO_FOUR">3 - 4 razy</option>
                                <option value="FIVE_PLUS">5 i więcej razy</option>
                            </select>
                        </label>

                        <div>
                            <span className="block text-gray-700 text-sm font-bold mb-2">Preferowane posiłki</span>
                            <div className="flex flex-wrap gap-3">
                                {availableMeals.map((meal) => (
                                    <label key={meal.value} className="flex items-center gap-2 cursor-pointer">
                                        <input
                                            type="checkbox"
                                            checked={preferredMealTypes.includes(meal.value)}
                                            onChange={() => handleMealToggle(meal.value)}
                                            className="accent-emerald-600 w-4 h-4"
                                        />
                                        <span className="text-sm">{meal.label}</span>
                                    </label>
                                ))}
                            </div>
                        </div>

                        <button
                            type="submit"
                            className="mt-4 bg-emerald-600 text-white font-bold py-3 px-4 rounded hover:bg-emerald-700"
                        >
                            {isUpdating ? 'Aktualizuj profil' : 'Zapisz profil i oblicz'}
                        </button>

                        {error && <p className="text-red-500 text-sm mt-2">{error}</p>}
                        {successMsg && <p className="text-emerald-600 text-sm mt-2 font-bold">{successMsg}</p>}
                    </form>
                </div>

                {profileResult && profileResult.calories && (
                    <div className="flex-1 bg-emerald-50 p-6 rounded-lg border border-emerald-100 flex flex-col justify-center">
                        <h3 className="text-xl font-bold text-emerald-800 mb-6 text-center">
                            Twoje dzienne zapotrzebowanie
                        </h3>

                        <div className="text-center mb-8">
                            <span className="text-5xl font-extrabold text-emerald-600">
                                {profileResult.calories}
                            </span>
                            <span className="text-emerald-800 font-semibold ml-2">kcal</span>
                        </div>

                        <div className="grid grid-cols-3 gap-4 text-center">
                            <div className="bg-white p-3 rounded shadow-sm">
                                <span className="block text-sm text-gray-500 font-semibold">Białko</span>
                                <span className="block text-xl font-bold text-gray-800">
                                    {profileResult.protein}g
                                </span>
                            </div>
                            <div className="bg-white p-3 rounded shadow-sm">
                                <span className="block text-sm text-gray-500 font-semibold">Tłuszcze</span>
                                <span className="block text-xl font-bold text-gray-800">{profileResult.fat}g</span>
                            </div>
                            <div className="bg-white p-3 rounded shadow-sm">
                                <span className="block text-sm text-gray-500 font-semibold">Węgle</span>
                                <span className="block text-xl font-bold text-gray-800">
                                    {profileResult.carbs}g
                                </span>
                            </div>
                        </div>
                    </div>
                )}
            </div>

            <div className="p-6 bg-white rounded-lg shadow-md flex flex-col gap-4">
                <h3 className="text-xl font-bold text-red-600">Twarde wykluczenia dietetyczne</h3>
                <p className="text-sm text-gray-600">
                    Kliknij tag, aby dodać go do wykluczeń lub usunąć z listy. Zmiany zapisują się automatycznie.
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
            </div>
        </div>
    );
}