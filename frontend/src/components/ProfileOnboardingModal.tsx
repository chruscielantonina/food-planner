import { useState } from 'react';
import axiosClient from '../api/axiosClient';
import TagSelector from './TagSelector';
import type { DietProfileSummary, MealType } from '../types/diary';

interface ProfileOnboardingModalProps {
    onComplete: (profile: DietProfileSummary) => void;
    onSkip: () => void;
}

const GOALS = [
    {
        value: 'LOSE_WEIGHT',
        label: 'Redukcja',
        description: 'Stopniowy spadek masy ciała w deficycie kalorycznym',
    },
    {
        value: 'MAINTAIN',
        label: 'Utrzymanie wagi',
        description: 'Zbilansowana dieta dopasowana do Twojego zapotrzebowania',
    },
    {
        value: 'GAIN_WEIGHT',
        label: 'Budowa masy',
        description: 'Nadwyżka kaloryczna wspierająca przyrost masy mięśniowej',
    },
];

const AVAILABLE_MEALS: { value: MealType; label: string }[] = [
    { value: 'BREAKFAST', label: 'Śniadanie' },
    { value: 'SECOND_BREAKFAST', label: 'Drugie śniadanie' },
    { value: 'LUNCH', label: 'Obiad' },
    { value: 'SNACK', label: 'Przekąska' },
    { value: 'DINNER', label: 'Kolacja' },
];

type StepNumber = 1 | 2 | 3 | 4;

export default function ProfileOnboardingModal({
                                                   onComplete,
                                                   onSkip,
                                               }: ProfileOnboardingModalProps) {
    const [step, setStep] = useState<StepNumber>(1);

    const [gender, setGender] = useState('FEMALE');
    const [heightCm, setHeightCm] = useState('');
    const [weightKg, setWeightKg] = useState('');
    const [dieteticGoal, setDieteticGoal] = useState('MAINTAIN');
    const [activityLevel, setActivityLevel] = useState('SEDENTARY');
    const [trainingQuantity, setTrainingQuantity] = useState('NONE');
    const [preferredMealTypes, setPreferredMealTypes] = useState<MealType[]>([
        'BREAKFAST',
        'LUNCH',
        'DINNER',
    ]);
    const [excludedTagIds, setExcludedTagIds] = useState<string[]>([]);

    const [saving, setSaving] = useState(false);
    const [error, setError] = useState('');

    const handleMealToggle = (meal: MealType) => {
        setPreferredMealTypes((prev) =>
            prev.includes(meal) ? prev.filter((m) => m !== meal) : [...prev, meal]
        );
    };

    const handleNext = () => {
        setError('');

        if (step === 1) {
            const parsedHeight = parseInt(heightCm, 10);
            const parsedWeight = parseFloat(weightKg);

            if (Number.isNaN(parsedHeight) || parsedHeight < 100 || parsedHeight > 250) {
                setError('Podaj poprawny wzrost w zakresie od 100 do 250 cm.');
                return;
            }
            if (Number.isNaN(parsedWeight) || parsedWeight <= 0) {
                setError('Podaj poprawną wagę większą od zera.');
                return;
            }
            setStep(2);
            return;
        }

        if (step === 2) {
            setStep(3);
            return;
        }

        if (step === 3) {
            setStep(4);
        }
    };

    const handleBack = () => {
        setError('');
        setStep((prev) => (prev > 1 ? ((prev - 1) as StepNumber) : 1));
    };

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();

        if (step < 4) {
            handleNext();
            return;
        }

        setError('');
        setSaving(true);

        try {
            const response = await axiosClient.post<DietProfileSummary>('/profile', {
                gender,
                dieteticGoal,
                heightCm: parseInt(heightCm, 10),
                weightKg: parseFloat(weightKg),
                activityLevel,
                trainingQuantity,
                preferredMealTypes,
            });

            if (excludedTagIds.length > 0) {
                await Promise.allSettled(
                    excludedTagIds.map((tagId) =>
                        axiosClient.post('/exclusions', { tagId })
                    )
                );
            }

            onComplete(response.data);
        } catch {
            setError('Nie udało się zapisać profilu. Sprawdź poprawność danych i spróbuj ponownie.');
        } finally {
            setSaving(false);
        }
    };

    return (
        <div className="fixed inset-0 z-50 bg-black/45 flex items-center justify-center p-4">
            <div className="bg-white rounded-2xl shadow-xl w-full max-w-lg max-h-[90vh] flex flex-col overflow-hidden">
                <div className="px-6 pt-5 pb-4 border-b border-gray-100">
                    <div className="flex items-center justify-between gap-4">
                        <div>
                            <p className="text-xs font-semibold uppercase tracking-wide text-emerald-700">
                                Krok {step} z 4
                            </p>
                            <h2 className="text-xl font-bold text-gray-800 mt-0.5">
                                {step === 1 && 'Podstawowe parametry'}
                                {step === 2 && 'Cel i tryb życia'}
                                {step === 3 && 'Twoje posiłki'}
                                {step === 4 && 'Wykluczenia dietetyczne'}
                            </h2>
                        </div>

                        <button
                            type="button"
                            onClick={onSkip}
                            className="text-sm font-medium text-gray-400 hover:text-gray-700 transition cursor-pointer"
                        >
                            Pomiń
                        </button>
                    </div>

                    <div className="grid grid-cols-4 gap-2 mt-4">
                        {[1, 2, 3, 4].map((idx) => (
                            <div
                                key={idx}
                                className={`h-1.5 rounded-full transition-colors ${
                                    idx <= step ? 'bg-emerald-600' : 'bg-gray-200'
                                }`}
                            />
                        ))}
                    </div>
                </div>

                <form onSubmit={handleSubmit} className="p-6 overflow-y-auto flex flex-col gap-5">
                    {step === 1 && (
                        <>
                            <p className="text-sm text-gray-500">
                                Uzupełnij kilka danych, a automatycznie wyliczymy Twoje dzienne zapotrzebowanie
                                kaloryczne i makroskładniki. Możesz to też zrobić później w ustawieniach profilu.
                            </p>

                            <div>
                                <span className="block text-sm font-semibold text-gray-700 mb-2">Płeć</span>
                                <div className="grid grid-cols-2 gap-3">
                                    {[
                                        { value: 'FEMALE', label: 'Kobieta' },
                                        { value: 'MALE', label: 'Mężczyzna' },
                                    ].map((option) => (
                                        <button
                                            key={option.value}
                                            type="button"
                                            onClick={() => setGender(option.value)}
                                            className={`py-3 px-4 rounded-xl border text-sm font-semibold transition cursor-pointer ${
                                                gender === option.value
                                                    ? 'border-emerald-600 bg-emerald-50 text-emerald-800'
                                                    : 'border-gray-200 bg-white text-gray-700 hover:bg-gray-50'
                                            }`}
                                        >
                                            {option.label}
                                        </button>
                                    ))}
                                </div>
                            </div>

                            <div className="grid grid-cols-2 gap-3">
                                <label>
                  <span className="block text-sm font-semibold text-gray-700 mb-1">
                    Wzrost (cm)
                  </span>
                                    <input
                                        type="number"
                                        min="100"
                                        max="250"
                                        placeholder="np. 168"
                                        value={heightCm}
                                        onChange={(e) => setHeightCm(e.target.value)}
                                        className="w-full border border-gray-300 rounded-xl px-3 py-2.5 text-sm focus:outline-none focus:border-emerald-500"
                                        required
                                    />
                                </label>

                                <label>
                  <span className="block text-sm font-semibold text-gray-700 mb-1">
                    Waga (kg)
                  </span>
                                    <input
                                        type="number"
                                        step="0.1"
                                        min="1"
                                        placeholder="np. 62.5"
                                        value={weightKg}
                                        onChange={(e) => setWeightKg(e.target.value)}
                                        className="w-full border border-gray-300 rounded-xl px-3 py-2.5 text-sm focus:outline-none focus:border-emerald-500"
                                        required
                                    />
                                </label>
                            </div>
                        </>
                    )}

                    {step === 2 && (
                        <>
                            <div>
                <span className="block text-sm font-semibold text-gray-700 mb-2">
                  Cel dietetyczny
                </span>
                                <div className="flex flex-col gap-2">
                                    {GOALS.map((goal) => (
                                        <button
                                            key={goal.value}
                                            type="button"
                                            onClick={() => setDieteticGoal(goal.value)}
                                            className={`w-full text-left px-4 py-3 rounded-xl border transition cursor-pointer ${
                                                dieteticGoal === goal.value
                                                    ? 'border-emerald-600 bg-emerald-50'
                                                    : 'border-gray-200 bg-white hover:bg-gray-50'
                                            }`}
                                        >
                      <span
                          className={`block text-sm font-semibold ${
                              dieteticGoal === goal.value ? 'text-emerald-800' : 'text-gray-800'
                          }`}
                      >
                        {goal.label}
                      </span>
                                            <span className="block text-xs text-gray-500 mt-0.5">{goal.description}</span>
                                        </button>
                                    ))}
                                </div>
                            </div>

                            <label>
                <span className="block text-sm font-semibold text-gray-700 mb-1">
                  Poziom aktywności na co dzień
                </span>
                                <select
                                    value={activityLevel}
                                    onChange={(e) => setActivityLevel(e.target.value)}
                                    className="w-full border border-gray-300 rounded-xl px-3 py-2.5 text-sm focus:outline-none focus:border-emerald-500 bg-white"
                                >
                                    <option value="SEDENTARY">Siedzący</option>
                                    <option value="LIGHT">Lekki</option>
                                    <option value="MODERATE">Umiarkowany</option>
                                    <option value="HIGH">Wysoki</option>
                                    <option value="VERY_HIGH">Bardzo wysoki</option>
                                </select>
                            </label>

                            <label>
                <span className="block text-sm font-semibold text-gray-700 mb-1">
                  Ilość treningów w tygodniu
                </span>
                                <select
                                    value={trainingQuantity}
                                    onChange={(e) => setTrainingQuantity(e.target.value)}
                                    className="w-full border border-gray-300 rounded-xl px-3 py-2.5 text-sm focus:outline-none focus:border-emerald-500 bg-white"
                                >
                                    <option value="NONE">Brak</option>
                                    <option value="ONE_TO_TWO">1 - 2 razy</option>
                                    <option value="THREE_TO_FOUR">3 - 4 razy</option>
                                    <option value="FIVE_PLUS">5 i więcej razy</option>
                                </select>
                            </label>
                        </>
                    )}

                    {step === 3 && (
                        <>
                            <p className="text-sm text-gray-500">
                                Wybierz posiłki, które chcesz mieć widoczne w swoim codziennym dzienniku.
                            </p>

                            <div className="flex flex-col gap-2">
                                {AVAILABLE_MEALS.map((meal) => {
                                    const checked = preferredMealTypes.includes(meal.value);
                                    return (
                                        <label
                                            key={meal.value}
                                            className={`flex items-center justify-between px-4 py-3 rounded-xl border transition cursor-pointer ${
                                                checked
                                                    ? 'border-emerald-600 bg-emerald-50/70'
                                                    : 'border-gray-200 bg-white hover:bg-gray-50'
                                            }`}
                                        >
                                            <span className="text-sm font-medium text-gray-800">{meal.label}</span>
                                            <input
                                                type="checkbox"
                                                checked={checked}
                                                onChange={() => handleMealToggle(meal.value)}
                                                className="accent-emerald-600 w-4 h-4"
                                            />
                                        </label>
                                    );
                                })}
                            </div>
                        </>
                    )}

                    {step === 4 && (
                        <>
                            <p className="text-sm text-gray-500">
                                Zaznacz tagi, których chcesz unikać (np. alergeny lub niepożądane produkty). Ten
                                krok jest opcjonalny — jeśli nie masz wykluczeń, od razu zapisz profil.
                            </p>

                            <TagSelector
                                selectedTagIds={excludedTagIds}
                                onChange={setExcludedTagIds}
                                label="Wykluczone tagi"
                                variant="danger"
                            />
                        </>
                    )}

                    {error && <p className="text-red-600 text-sm font-medium">{error}</p>}

                    <div className="flex items-center justify-between gap-3 pt-2 border-t border-gray-100">
                        {step === 1 ? (
                            <div />
                        ) : (
                            <button
                                type="button"
                                onClick={handleBack}
                                className="px-4 py-2.5 rounded-xl text-sm font-medium text-gray-700 bg-gray-100 hover:bg-gray-200 transition cursor-pointer"
                            >
                                Wstecz
                            </button>
                        )}

                        <button
                            type="submit"
                            disabled={saving}
                            className="px-5 py-2.5 rounded-xl text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer disabled:opacity-60"
                        >
                            {step < 4 ? 'Dalej' : saving ? 'Zapisywanie...' : 'Zapisz i oblicz cele'}
                        </button>
                    </div>
                </form>
            </div>
        </div>
    );
}