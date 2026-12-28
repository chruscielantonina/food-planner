import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import TagSelector from './TagSelector';
import IngredientExclusionPicker, { type ExcludedIngredient } from './IngredientExclusionPicker';
import type { DietProfileSummary, MealType } from '../types/diary';

/** Properties of the profile wizard. */
interface ProfileOnboardingModalProps {
    /** Called with the created profile. */
    onComplete: (profile: DietProfileSummary) => void;
    /** Closes the wizard without creating a profile. */
    onSkip: () => void;
}

/** Available genders. */
const GENDERS = ['FEMALE', 'MALE'];
/** Available goals of the diet. */
const GOALS = ['LOSE_WEIGHT', 'MAINTAIN', 'GAIN_WEIGHT'];
/** Available activity levels. */
const ACTIVITIES = ['SEDENTARY', 'LIGHT', 'MODERATE', 'HIGH', 'VERY_HIGH'];
/** Available ranges of training sessions per week. */
const TRAININGS = ['NONE', 'ONE_TO_TWO', 'THREE_TO_FOUR', 'FIVE_PLUS'];
/** Available meal types in the order of the day. */
const MEAL_VALUES: MealType[] = ['BREAKFAST', 'SECOND_BREAKFAST', 'LUNCH', 'SNACK', 'DINNER'];

/** CSS classes shared by the drop-down fields. */
const SELECT_CLASS =
    'w-full border border-gray-300 rounded-xl px-3 py-2.5 text-sm focus:outline-none focus:border-emerald-500 bg-white';

/** Number of the current step. */
type StepNumber = 1 | 2 | 3 | 4;

/**
 * Wizard that helps a new user create a dietetic profile. In four steps it asks for body data, the goal and
 * activity, preferred meals and exclusions. The profile is saved at the end, and the wizard can be skipped.
 */
export default function ProfileOnboardingModal({
                                                   onComplete,
                                                   onSkip,
                                               }: ProfileOnboardingModalProps) {
    const { t } = useTranslation();

    /** Current step of the wizard. */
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
    /** Ids of the tags to exclude, saved together with the profile. */
    const [excludedTagIds, setExcludedTagIds] = useState<string[]>([]);
    /** Ingredients to exclude, saved together with the profile. */
    const [excludedIngredients, setExcludedIngredients] = useState<ExcludedIngredient[]>([]);

    const [saving, setSaving] = useState(false);
    const [error, setError] = useState('');

    /** Selects or unselects a preferred meal type. */
    const handleMealToggle = (meal: MealType) => {
        setPreferredMealTypes((prev) =>
            prev.includes(meal) ? prev.filter((m) => m !== meal) : [...prev, meal]
        );
    };

    /** Goes to the next step; the height and weight are checked in the first one. */
    const handleNext = () => {
        setError('');

        if (step === 1) {
            const parsedHeight = parseInt(heightCm, 10);
            const parsedWeight = parseFloat(weightKg);

            if (Number.isNaN(parsedHeight) || parsedHeight < 100 || parsedHeight > 250) {
                setError(t('onboarding.heightError'));
                return;
            }
            if (Number.isNaN(parsedWeight) || parsedWeight < 30 || parsedWeight > 300) {
                setError(t('onboarding.weightError'));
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

    /** Goes back to the previous step. */
    const handleBack = () => {
        setError('');
        setStep((prev) => (prev > 1 ? ((prev - 1) as StepNumber) : 1));
    };

    /** Saves the profile and then the exclusions in the last step; in earlier ones goes to the next step. */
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

            const exclusionRequests = [
                ...excludedTagIds.map((tagId) => ({ tagId })),
                ...excludedIngredients.map((ingredient) => ({ ingredientId: ingredient.id })),
            ];
            if (exclusionRequests.length > 0) {
                await Promise.allSettled(
                    exclusionRequests.map((request) => axiosClient.post('/exclusions', request))
                );
            }

            onComplete(response.data);
        } catch {
            setError(t('onboarding.saveError'));
        } finally {
            setSaving(false);
        }
    };

    /** Text of the main button, which depends on the step. */
    const submitLabel =
        step < 4
            ? t('onboarding.next')
            : saving
                ? t('onboarding.saving')
                : t('onboarding.submit');

    return (
        <div className="fixed inset-0 z-50 bg-black/45 flex items-center justify-center p-4">
            <div className="bg-white rounded-2xl shadow-xl w-full max-w-lg max-h-[90vh] flex flex-col overflow-hidden">
                <div className="px-6 pt-5 pb-4 border-b border-gray-100">
                    <div className="flex items-center justify-between gap-4">
                        <div>
                            <p className="text-xs font-semibold uppercase tracking-wide text-emerald-700">
                                {t('onboarding.step', { step })}
                            </p>
                            <h2 className="text-xl font-bold text-gray-800 mt-0.5">
                                {t(`onboarding.step${step}Title`)}
                            </h2>
                        </div>

                        <button
                            type="button"
                            onClick={onSkip}
                            className="text-sm font-medium text-gray-400 hover:text-gray-700 transition cursor-pointer"
                        >
                            {t('onboarding.skip')}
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
                            <p className="text-sm text-gray-500">{t('onboarding.intro')}</p>

                            <div>
                                <span className="block text-sm font-semibold text-gray-700 mb-2">
                                    {t('dietProfile.rowGender')}
                                </span>
                                <div className="grid grid-cols-2 gap-3">
                                    {GENDERS.map((value) => (
                                        <button
                                            key={value}
                                            type="button"
                                            onClick={() => setGender(value)}
                                            aria-pressed={gender === value}
                                            className={`py-3 px-4 rounded-xl border text-sm font-semibold transition cursor-pointer ${
                                                gender === value
                                                    ? 'border-emerald-600 bg-emerald-50 text-emerald-800'
                                                    : 'border-gray-200 bg-white text-gray-700 hover:bg-gray-50'
                                            }`}
                                        >
                                            {t(`gender.${value}`)}
                                        </button>
                                    ))}
                                </div>
                            </div>

                            <div className="grid grid-cols-2 gap-3">
                                <label>
                                    <span className="block text-sm font-semibold text-gray-700 mb-1">
                                        {t('dietProfile.fieldHeight')}
                                    </span>
                                    <input
                                        type="number"
                                        min="100"
                                        max="250"
                                        placeholder={t('onboarding.heightPlaceholder')}
                                        value={heightCm}
                                        onChange={(e) => setHeightCm(e.target.value)}
                                        className="w-full border border-gray-300 rounded-xl px-3 py-2.5 text-sm focus:outline-none focus:border-emerald-500"
                                        required
                                    />
                                </label>

                                <label>
                                    <span className="block text-sm font-semibold text-gray-700 mb-1">
                                        {t('dietProfile.fieldWeight')}
                                    </span>
                                    <input
                                        type="number"
                                        step="0.1"
                                        min="1"
                                        placeholder={t('onboarding.weightPlaceholder')}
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
                                    {t('dietProfile.rowGoal')}
                                </span>
                                <div className="flex flex-col gap-2">
                                    {GOALS.map((value) => (
                                        <button
                                            key={value}
                                            type="button"
                                            onClick={() => setDieteticGoal(value)}
                                            aria-pressed={dieteticGoal === value}
                                            className={`w-full text-left px-4 py-3 rounded-xl border transition cursor-pointer ${
                                                dieteticGoal === value
                                                    ? 'border-emerald-600 bg-emerald-50'
                                                    : 'border-gray-200 bg-white hover:bg-gray-50'
                                            }`}
                                        >
                                            <span
                                                className={`block text-sm font-semibold ${
                                                    dieteticGoal === value ? 'text-emerald-800' : 'text-gray-800'
                                                }`}
                                            >
                                                {t(`goal.${value}`)}
                                            </span>
                                            <span className="block text-xs text-gray-500 mt-0.5">
                                                {t(`onboarding.goalDesc.${value}`)}
                                            </span>
                                        </button>
                                    ))}
                                </div>
                            </div>

                            <label>
                                <span className="block text-sm font-semibold text-gray-700 mb-1">
                                    {t('onboarding.dailyActivity')}
                                </span>
                                <select
                                    value={activityLevel}
                                    onChange={(e) => setActivityLevel(e.target.value)}
                                    className={SELECT_CLASS}
                                >
                                    {ACTIVITIES.map((value) => (
                                        <option key={value} value={value}>
                                            {t(`activity.${value}`)}
                                        </option>
                                    ))}
                                </select>
                            </label>

                            <label>
                                <span className="block text-sm font-semibold text-gray-700 mb-1">
                                    {t('dietProfile.rowTraining')}
                                </span>
                                <select
                                    value={trainingQuantity}
                                    onChange={(e) => setTrainingQuantity(e.target.value)}
                                    className={SELECT_CLASS}
                                >
                                    {TRAININGS.map((value) => (
                                        <option key={value} value={value}>
                                            {t(`training.${value}`)}
                                        </option>
                                    ))}
                                </select>
                            </label>
                        </>
                    )}

                    {step === 3 && (
                        <>
                            <p className="text-sm text-gray-500">{t('onboarding.mealsIntro')}</p>

                            <div className="flex flex-col gap-2">
                                {MEAL_VALUES.map((meal) => {
                                    const checked = preferredMealTypes.includes(meal);
                                    return (
                                        <label
                                            key={meal}
                                            className={`flex items-center justify-between px-4 py-3 rounded-xl border transition cursor-pointer ${
                                                checked
                                                    ? 'border-emerald-600 bg-emerald-50/70'
                                                    : 'border-gray-200 bg-white hover:bg-gray-50'
                                            }`}
                                        >
                                            <span className="text-sm font-medium text-gray-800">
                                                {t(`mealTypes.${meal}`)}
                                            </span>
                                            <input
                                                type="checkbox"
                                                checked={checked}
                                                onChange={() => handleMealToggle(meal)}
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
                            <p className="text-sm text-gray-500">{t('onboarding.exclusionsIntro')}</p>

                            <TagSelector
                                selectedTagIds={excludedTagIds}
                                onChange={setExcludedTagIds}
                                label={t('dietProfile.excludedTags')}
                                variant="danger"
                            />

                            <div className="pt-3 border-t border-gray-100">
                                <IngredientExclusionPicker
                                    label={t('dietProfile.excludedIngredients')}
                                    selected={excludedIngredients}
                                    onAdd={(ingredient) =>
                                        setExcludedIngredients((prev) => [
                                            ...prev,
                                            { id: ingredient.id, name: ingredient.name, nameEn: ingredient.nameEn },
                                        ])
                                    }
                                    onRemove={(ingredientId) =>
                                        setExcludedIngredients((prev) => prev.filter((i) => i.id !== ingredientId))
                                    }
                                />
                            </div>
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
                                {t('onboarding.back')}
                            </button>
                        )}

                        <button
                            type="submit"
                            disabled={saving}
                            className="px-5 py-2.5 rounded-xl text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer disabled:opacity-60"
                        >
                            {submitLabel}
                        </button>
                    </div>
                </form>
            </div>
        </div>
    );
}