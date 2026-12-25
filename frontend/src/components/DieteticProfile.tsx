import { useState, useEffect, type ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import axios from 'axios';
import axiosClient from '../api/axiosClient';
import TagSelector from './TagSelector';
import { localizedName } from '../utils/localizedName';
import IngredientExclusionPicker, { type ExcludedIngredient } from './IngredientExclusionPicker';
import type { Ingredient } from '../types/ingredient';

/** Dietetic profile of the user, as returned by the backend. */
interface ProfileResponse {
    /** Unique identifier of the profile. */
    id?: string;
    /** Gender of the user, used to calculate the calorie needs. */
    gender: string;
    /** Goal of the diet: losing, maintaining or gaining weight. */
    dieteticGoal: string;
    /** Height in centimetres. */
    heightCm: number;
    /** Body weight in kilograms. */
    weightKg: number;
    /** Level of daily physical activity. */
    activityLevel: string;
    /** Number of training sessions per week, as a range. */
    trainingQuantity: string;
    /** Meal types the user eats during the day. */
    preferredMealTypes: string[];
    /** Daily calorie target in kcal. */
    targetCalories?: number;
    /** Daily protein target in grams. */
    targetProteinG?: number;
    /** Daily fat target in grams. */
    targetFatsG?: number;
    /** Daily carbohydrate target in grams. */
    targetCarbsG?: number;
}

/** Tag or ingredient excluded by the user. Exactly one of the two is set. */
interface UserExclusionResponse {
    /** Unique identifier of the exclusion. */
    id: string;
    /** Id of the user who added the exclusion. */
    userId: string;
    /** Id of the excluded ingredient, or null for a tag. */
    ingredientId: string | null;
    /** Name of the excluded ingredient, or null for a tag. */
    ingredientName: string | null;
    /** English name of the excluded ingredient. */
    ingredientNameEn?: string | null;
    /** Id of the excluded tag, or null for an ingredient. */
    tagId: string | null;
    /** Name of the excluded tag, or null for an ingredient. */
    tagName: string | null;
    /** English name of the excluded tag. */
    tagNameEn?: string | null;
}

/** Profile values edited in the forms. Numbers are kept as text, exactly as typed. */
interface ProfileValues {
    /** Selected gender. */
    gender: string;
    /** Selected goal of the diet. */
    dieteticGoal: string;
    /** Typed height in centimetres. */
    heightCm: string;
    /** Typed body weight in kilograms. */
    weightKg: string;
    /** Selected activity level. */
    activityLevel: string;
    /** Selected number of training sessions per week. */
    trainingQuantity: string;
    /** Selected meal types. */
    preferredMealTypes: string[];
}

/** Part of the profile whose edit window is open; `setup` is the form with all fields. */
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

/** Available genders. */
const GENDERS = ['FEMALE', 'MALE'];
/** Available goals of the diet. */
const GOALS = ['LOSE_WEIGHT', 'MAINTAIN', 'GAIN_WEIGHT'];
/** Available activity levels. */
const ACTIVITIES = ['SEDENTARY', 'LIGHT', 'MODERATE', 'HIGH', 'VERY_HIGH'];
/** Available ranges of training sessions per week. */
const TRAININGS = ['NONE', 'ONE_TO_TWO', 'THREE_TO_FOUR', 'FIVE_PLUS'];
/** Available meal types in the order of the day. */
const MEAL_VALUES = ['BREAKFAST', 'SECOND_BREAKFAST', 'LUNCH', 'SNACK', 'DINNER'];

/** CSS classes shared by the form fields. */
const INPUT_CLASS =
    'w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500';

/**
 * Outline icon of a profile row.
 *
 * @param className - CSS classes with the icon color
 * @param children - shapes that make up the icon
 */
function RowIcon({ className = 'text-gray-500', children }: { className?: string; children: ReactNode }) {
    return (
        <svg
            className={`w-5 h-5 shrink-0 ${className}`}
            fill="none"
            stroke="currentColor"
            strokeWidth={1.8}
            viewBox="0 0 24 24"
        >
            {children}
        </svg>
    );
}

/** Properties of a profile row. */
interface SummaryRowProps {
    /** Icon shown on the left. */
    icon: ReactNode;
    /** Name of the profile field. */
    title: string;
    /** Current value of the field, ready to be shown. */
    value: string;
    /** Opens the edit window of the field. */
    onClick: () => void;
    /** True when the row cannot be clicked, e.g. while loading. */
    disabled?: boolean;
    /** CSS classes with the corner radius of the row. */
    shape?: string;
    /** CSS class with the border color on hover. */
    hoverBorder?: string;
}

/** Clickable row with one profile field and its current value. */
function SummaryRow({
                        icon,
                        title,
                        value,
                        onClick,
                        disabled = false,
                        shape = 'rounded-md',
                        hoverBorder = 'hover:border-emerald-400',
                    }: SummaryRowProps) {
    return (
        <button
            type="button"
            onClick={onClick}
            disabled={disabled}
            className={`w-full text-left bg-white border border-gray-200 ${shape} px-5 py-4 hover:bg-gray-50 ${hoverBorder} transition flex items-center justify-between gap-4 cursor-pointer disabled:opacity-60`}
        >
            <div className="flex items-center gap-4">
                {icon}
                <div>
                    <p className="text-sm font-semibold text-gray-800">{title}</p>
                    <p className="text-sm text-gray-500">{value}</p>
                </div>
            </div>
            <span className="text-gray-400 text-lg">›</span>
        </button>
    );
}

/** Properties of the shared window frame. */
interface ModalFrameProps {
    /** Title shown in the header. */
    title: string;
    /** Closes the window. */
    onClose: () => void;
    /** CSS classes with the size of the window. */
    panelClassName?: string;
    /** Content of the window. */
    children: ReactNode;
}

/** Frame shared by all edit windows of the profile: a dimmed background, a header and a close button. */
function ModalFrame({ title, onClose, panelClassName = 'max-w-md', children }: ModalFrameProps) {
    const { t } = useTranslation();
    return (
        <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
            <div className={`bg-white rounded-2xl shadow-xl w-full overflow-hidden ${panelClassName}`}>
                <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
                    <h2 className="text-lg font-bold text-gray-800">{title}</h2>
                    <button
                        type="button"
                        onClick={onClose}
                        aria-label={t('common.cancel')}
                        className="text-gray-400 hover:text-gray-700 text-xl leading-none px-1 cursor-pointer"
                    >
                        ×
                    </button>
                </div>
                {children}
            </div>
        </div>
    );
}

/** Properties of the shared edit form. */
interface EditFormProps {
    /** Called when the form is submitted. */
    onSubmit: (e: React.FormEvent) => void;
    /** Closes the form without saving. */
    onCancel: () => void;
    /** Error message shown above the buttons; empty when there is none. */
    error: string;
    /** Text of the submit button, "Save" by default. */
    submitLabel?: string;
    /** CSS classes with the layout of the form. */
    className?: string;
    /** Fields of the form. */
    children: ReactNode;
}

/** Form with an error message and the cancel and save buttons, shared by the edit windows. */
function EditForm({
                      onSubmit,
                      onCancel,
                      error,
                      submitLabel,
                      className = 'p-6 flex flex-col gap-4',
                      children,
                  }: EditFormProps) {
    const { t } = useTranslation();
    return (
        <form onSubmit={onSubmit} className={className}>
            {children}

            {error && <p className="text-red-500 text-sm">{error}</p>}

            <div className="flex justify-end gap-2 pt-2">
                <button
                    type="button"
                    onClick={onCancel}
                    className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-100 hover:bg-gray-200 transition cursor-pointer"
                >
                    {t('common.cancel')}
                </button>
                <button
                    type="submit"
                    className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer"
                >
                    {submitLabel ?? t('common.save')}
                </button>
            </div>
        </form>
    );
}

/** Properties of a drop-down field. */
interface SelectFieldProps {
    /** Label shown above the field. */
    label: string;
    /** Selected option. */
    value: string;
    /** Called with the newly selected option. */
    onChange: (value: string) => void;
    /** Available options. */
    options: string[];
    /** Prefix of the translation keys of the options, e.g. `gender`. */
    prefix: string;
}

/** Drop-down field with translated options. */
function SelectField({ label, value, onChange, options, prefix }: SelectFieldProps) {
    const { t } = useTranslation();
    return (
        <label>
            <span className="block text-gray-700 text-sm font-semibold mb-1">{label}</span>
            <select value={value} onChange={(e) => onChange(e.target.value)} className={INPUT_CLASS}>
                {options.map((option) => (
                    <option key={option} value={option}>
                        {t(`${prefix}.${option}`)}
                    </option>
                ))}
            </select>
        </label>
    );
}

/**
 * Dietetic profile page. It shows the body data, goal, activity, preferred meals and exclusions of the user,
 * and every row opens a window for editing that value. A user without a profile can fill in all values at once.
 * Saving the profile makes the backend calculate the calorie and macronutrient targets again.
 */
export default function DieteticProfile() {
    const { t, i18n } = useTranslation();
    const isEn = i18n.language.startsWith('en');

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

    /** Profile returned by the backend, including the calculated targets. */
    const [profileResult, setProfileResult] = useState<ProfileResponse | null>(null);
    /** True when the user already has a saved profile. */
    const [hasProfile, setHasProfile] = useState(false);
    const [loading, setLoading] = useState(true);
    const [loadError, setLoadError] = useState('');

    /** Part of the profile that is being edited, or null when no window is open. */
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

    /** Tags and ingredients excluded by the user. */
    const [exclusions, setExclusions] = useState<UserExclusionResponse[]>([]);
    const [exclusionError, setExclusionError] = useState('');
    const [exclusionStatus, setExclusionStatus] = useState('');

    /**
     * Loads the profile and the exclusions once, when the page opens. A missing profile (404) is not an error.
     */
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
            } catch (err) {
                if (axios.isAxiosError(err) && err.response && err.response.status !== 404) {
                    setLoadError(t('dietProfile.loadError'));
                }
            } finally {
                setLoading(false);
            }
        };

        const fetchExclusions = async () => {
            try {
                const response = await axiosClient.get<UserExclusionResponse[]>('/exclusions');
                setExclusions(response.data);
            } catch {
                setExclusionError(t('dietProfile.exclusionLoadError'));
            }
        };

        fetchProfile();
        fetchExclusions();
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, []);

    /** Closes the open edit window. */
    const closeModal = () => setActiveModal(null);

    /** Opens the window of the given section and fills the form with the current values. */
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

    /** Saves the profile. Until the height and weight are known, a new profile is kept only on the page. */
    const persistProfile = async (nextValues: ProfileValues, successText: string) => {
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

        const applyLocally = () => {
            setGender(nextValues.gender);
            setDieteticGoal(nextValues.dieteticGoal);
            setHeightCm(nextValues.heightCm);
            setWeightKg(nextValues.weightKg);
            setActivityLevel(nextValues.activityLevel);
            setTrainingQuantity(nextValues.trainingQuantity);
            setPreferredMealTypes(nextValues.preferredMealTypes);
        };

        if (!hasProfile && !hasRequiredNumbers) {
            applyLocally();
            setActiveModal(null);
            setStatusMsg(t('dietProfile.savedIncomplete'));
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

            applyLocally();
            setProfileResult(response.data);
            setHasProfile(true);
            setActiveModal(null);
            setStatusMsg(successText);
        } catch {
            setModalError(t('dietProfile.saveError'));
        }
    };

    /** Creates a submit handler that saves the current profile with the given fields changed. */
    const submitWith = (overrides: Partial<ProfileValues>, successText: string) => (e: React.FormEvent) => {
        e.preventDefault();
        persistProfile(
            {
                gender,
                dieteticGoal,
                heightCm,
                weightKg,
                activityLevel,
                trainingQuantity,
                preferredMealTypes,
                ...overrides,
            },
            successText
        );
    };

    /** Selects or unselects a preferred meal type in the form. */
    const handleFormMealToggle = (meal: string) => {
        setFormMeals((prev) =>
            prev.includes(meal) ? prev.filter((m) => m !== meal) : [...prev, meal]
        );
    };

    /** Exclusions that refer to tags. */
    const tagExclusions = exclusions.filter((e) => e.tagId !== null);
    /** Exclusions that refer to single ingredients. */
    const ingredientExclusions = exclusions.filter((e) => e.ingredientId !== null);

    /** Ids of the excluded tags. */
    const selectedExcludedTagIds = tagExclusions
        .map((e) => e.tagId)
        .filter((id): id is string => id !== null);

    /**
     * Compares the new selection of tags with the saved one, and adds or removes the exclusion that changed.
     */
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
                setExclusions((prev) => [...prev, response.data]);
                setExclusionStatus(t('dietProfile.exclusionAdded'));
            } catch {
                setExclusionError(t('dietProfile.exclusionAddError'));
            }
        }

        if (removedTagId) {
            const target = tagExclusions.find((e) => e.tagId === removedTagId);
            if (!target) return;

            try {
                await axiosClient.delete(`/exclusions/${target.id}`);
                setExclusions((prev) => prev.filter((e) => e.id !== target.id));
                setExclusionStatus(t('dietProfile.exclusionRemoved'));
            } catch {
                setExclusionError(t('dietProfile.exclusionRemoveError'));
            }
        }
    };

    /** Excluded ingredients in the form used by the ingredient picker. */
    const excludedIngredients: ExcludedIngredient[] = ingredientExclusions.map((e) => ({
        id: e.ingredientId as string,
        name: e.ingredientName ?? '',
        nameEn: e.ingredientNameEn,
    }));

    /** Adds an ingredient to the exclusions. */
    const handleAddIngredientExclusion = async (ingredient: Ingredient) => {
        const ingredientId = ingredient.id;
        setExclusionError('');
        setExclusionStatus('');
        try {
            const response = await axiosClient.post<UserExclusionResponse>('/exclusions', { ingredientId });
            setExclusions((prev) => [...prev, response.data]);
            setExclusionStatus(t('dietProfile.exclusionAdded'));
        } catch {
            setExclusionError(t('dietProfile.exclusionAddError'));
        }
    };

    /** Removes an ingredient from the exclusions. */
    const handleRemoveIngredientExclusion = async (ingredientId: string) => {
        const exclusion = ingredientExclusions.find((e) => e.ingredientId === ingredientId);
        if (!exclusion) return;
        setExclusionError('');
        setExclusionStatus('');
        try {
            await axiosClient.delete(`/exclusions/${exclusion.id}`);
            setExclusions((prev) => prev.filter((e) => e.id !== exclusion.id));
            setExclusionStatus(t('dietProfile.exclusionRemoved'));
        } catch {
            setExclusionError(t('dietProfile.exclusionRemoveError'));
        }
    };

    /** Names of the preferred meals joined into one text. */
    const formattedMeals =
        preferredMealTypes.length > 0
            ? MEAL_VALUES.filter((m) => preferredMealTypes.includes(m))
                .map((m) => t(`mealTypes.${m}`))
                .join(', ')
            : t('dietProfile.noneSelected');

    /** Daily targets joined into one text. */
    const formattedTargets =
        profileResult && profileResult.targetCalories
            ? `${profileResult.targetCalories} kcal · ${t('macros.proteinShort')}: ${Math.round(profileResult.targetProteinG ?? 0)}g · ${t('macros.fatShort')}: ${Math.round(profileResult.targetFatsG ?? 0)}g · ${t('macros.carbsShort')}: ${Math.round(profileResult.targetCarbsG ?? 0)}g`
            : t('dietProfile.notCalculated');

    /** Names of all exclusions: tags first, then single ingredients. */
    const exclusionNames = [
        ...tagExclusions
            .filter((e) => e.tagName)
            .map((e) => localizedName(e.tagName as string, e.tagNameEn, isEn)),
        ...ingredientExclusions
            .filter((e) => e.ingredientName)
            .map((e) => localizedName(e.ingredientName as string, e.ingredientNameEn, isEn)),
    ];
    /** Names of the exclusions joined into one text. */
    const formattedExclusions =
        exclusionNames.length > 0 ? exclusionNames.join(', ') : t('dietProfile.noExclusions');

    /** Returns the value, or the "loading" label until the profile is loaded. */
    const valueOrLoading = (value: string) => (loading ? t('common.loading') : value);

    return (
        <div className="max-w-2xl mx-auto mt-10 pb-12 flex flex-col gap-5">
            <Link
                to="/profile"
                className="inline-flex items-center gap-1.5 text-sm font-medium text-emerald-700 hover:text-emerald-900 w-fit"
            >
                {t('account.back')}
            </Link>

            <h1 className="text-3xl font-bold text-gray-800">{t('dietProfile.title')}</h1>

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
                            {t('dietProfile.noProfileTitle')}
                        </p>
                        <p className="text-sm text-gray-500 mt-0.5">{t('dietProfile.noProfileHint')}</p>
                    </div>
                    <button
                        type="button"
                        onClick={() => openModal('setup')}
                        className="bg-emerald-600 text-white text-sm font-bold px-4 py-2.5 rounded-xl hover:bg-emerald-700 transition cursor-pointer"
                    >
                        {t('dietProfile.completeProfile')}
                    </button>
                </div>
            )}

            <div className="flex flex-col gap-1.5">
                <Link
                    to="/profile/targets"
                    className="w-full text-left bg-white border border-gray-200 rounded-t-2xl rounded-b-md px-5 py-4 hover:bg-gray-50 hover:border-emerald-400 transition flex items-center justify-between gap-4"
                >
                    <div className="flex items-center gap-4">
                        <RowIcon className="text-emerald-600">
                            <path strokeLinecap="round" strokeLinejoin="round" d="M4 19h16M7 15v-4M12 15V7M17 15v-6" />
                        </RowIcon>
                        <div>
                            <p className="text-sm font-semibold text-gray-800">{t('dietProfile.targetsTitle')}</p>
                            <p className="text-sm text-gray-500">{valueOrLoading(formattedTargets)}</p>
                        </div>
                    </div>
                    <span className="text-gray-400 text-lg">›</span>
                </Link>

                <SummaryRow
                    icon={
                        <RowIcon>
                            <circle cx="12" cy="8" r="4" />
                            <path strokeLinecap="round" d="M5 20c1.4-3.5 4-5 7-5s5.6 1.5 7 5" />
                        </RowIcon>
                    }
                    title={t('dietProfile.rowGender')}
                    value={valueOrLoading(t(`gender.${gender}`, { defaultValue: gender }))}
                    onClick={() => openModal('gender')}
                    disabled={loading}
                />

                <SummaryRow
                    icon={
                        <RowIcon>
                            <path strokeLinecap="round" strokeLinejoin="round" d="M8 3v18M8 6h4M8 10h2M8 14h4M8 18h2" />
                        </RowIcon>
                    }
                    title={t('dietProfile.rowHeight')}
                    value={valueOrLoading(heightCm ? `${heightCm} cm` : t('dietProfile.notSet'))}
                    onClick={() => openModal('height')}
                    disabled={loading}
                />

                <SummaryRow
                    icon={
                        <RowIcon>
                            <rect x="4" y="4" width="16" height="16" rx="3" />
                            <path strokeLinecap="round" d="M9 10a3 3 0 0 1 6 0l-3 3" />
                        </RowIcon>
                    }
                    title={t('dietProfile.rowWeight')}
                    value={valueOrLoading(weightKg ? `${weightKg} kg` : t('dietProfile.notSet'))}
                    onClick={() => openModal('weight')}
                    disabled={loading}
                />

                <SummaryRow
                    icon={
                        <RowIcon>
                            <circle cx="12" cy="12" r="8" />
                            <circle cx="12" cy="12" r="4" />
                            <circle cx="12" cy="12" r="1" fill="currentColor" />
                        </RowIcon>
                    }
                    title={t('dietProfile.rowGoal')}
                    value={valueOrLoading(t(`goal.${dieteticGoal}`, { defaultValue: dieteticGoal }))}
                    onClick={() => openModal('goal')}
                    disabled={loading}
                />

                <SummaryRow
                    icon={
                        <RowIcon>
                            <path strokeLinecap="round" strokeLinejoin="round" d="M13 3 4 14h7l-1 7 9-11h-7l1-7Z" />
                        </RowIcon>
                    }
                    title={t('dietProfile.rowActivity')}
                    value={valueOrLoading(t(`activity.${activityLevel}`, { defaultValue: activityLevel }))}
                    onClick={() => openModal('activity')}
                    disabled={loading}
                />

                <SummaryRow
                    icon={
                        <RowIcon>
                            <rect x="3" y="5" width="18" height="16" rx="2" />
                            <path strokeLinecap="round" d="M8 3v4M16 3v4M3 10h18" />
                        </RowIcon>
                    }
                    title={t('dietProfile.rowTraining')}
                    value={valueOrLoading(t(`training.${trainingQuantity}`, { defaultValue: trainingQuantity }))}
                    onClick={() => openModal('training')}
                    disabled={loading}
                />

                <SummaryRow
                    icon={
                        <RowIcon>
                            <path strokeLinecap="round" d="M7 4v16M4 4v5a3 3 0 0 0 6 0V4M17 4v16M17 4c2.5 0 3 2.5 3 5h-3" />
                        </RowIcon>
                    }
                    title={t('dietProfile.rowMeals')}
                    value={valueOrLoading(formattedMeals)}
                    onClick={() => openModal('meals')}
                    disabled={loading}
                />

                <SummaryRow
                    icon={
                        <RowIcon className="text-red-500">
                            <circle cx="12" cy="12" r="9" />
                            <path strokeLinecap="round" d="M6.5 6.5l11 11" />
                        </RowIcon>
                    }
                    title={t('dietProfile.rowExclusions')}
                    value={formattedExclusions}
                    onClick={() => openModal('exclusions')}
                    shape="rounded-t-md rounded-b-2xl"
                    hoverBorder="hover:border-red-300"
                />
            </div>

            {activeModal === 'setup' && (
                <ModalFrame
                    title={t('dietProfile.setupTitle')}
                    onClose={closeModal}
                    panelClassName="max-w-lg max-h-[90vh] flex flex-col"
                >
                    <EditForm
                        onSubmit={submitWith(
                            {
                                gender: formGender,
                                dieteticGoal: formGoal,
                                heightCm: formHeight,
                                weightKg: formWeight,
                                activityLevel: formActivity,
                                trainingQuantity: formTraining,
                                preferredMealTypes: formMeals,
                            },
                            t('dietProfile.created')
                        )}
                        onCancel={closeModal}
                        error={modalError}
                        submitLabel={t('dietProfile.setupSubmit')}
                        className="p-6 overflow-y-auto flex flex-col gap-4"
                    >
                        <SelectField
                            label={t('dietProfile.rowGender')}
                            value={formGender}
                            onChange={setFormGender}
                            options={GENDERS}
                            prefix="gender"
                        />

                        <div className="grid grid-cols-2 gap-3">
                            <label>
                                <span className="block text-gray-700 text-sm font-semibold mb-1">
                                    {t('dietProfile.fieldHeight')}
                                </span>
                                <input
                                    type="number"
                                    min="100"
                                    max="250"
                                    value={formHeight}
                                    onChange={(e) => setFormHeight(e.target.value)}
                                    className={INPUT_CLASS}
                                    required
                                />
                            </label>

                            <label>
                                <span className="block text-gray-700 text-sm font-semibold mb-1">
                                    {t('dietProfile.fieldWeight')}
                                </span>
                                <input
                                    type="number"
                                    step="0.1"
                                    min="1"
                                    value={formWeight}
                                    onChange={(e) => setFormWeight(e.target.value)}
                                    className={INPUT_CLASS}
                                    required
                                />
                            </label>
                        </div>

                        <SelectField
                            label={t('dietProfile.rowGoal')}
                            value={formGoal}
                            onChange={setFormGoal}
                            options={GOALS}
                            prefix="goal"
                        />

                        <SelectField
                            label={t('dietProfile.rowActivity')}
                            value={formActivity}
                            onChange={setFormActivity}
                            options={ACTIVITIES}
                            prefix="activity"
                        />

                        <SelectField
                            label={t('dietProfile.fieldTraining')}
                            value={formTraining}
                            onChange={setFormTraining}
                            options={TRAININGS}
                            prefix="training"
                        />

                        <div>
                            <span className="block text-gray-700 text-sm font-semibold mb-2">
                                {t('dietProfile.rowMeals')}
                            </span>
                            <div className="flex flex-wrap gap-3">
                                {MEAL_VALUES.map((meal) => (
                                    <label key={meal} className="flex items-center gap-2 cursor-pointer">
                                        <input
                                            type="checkbox"
                                            checked={formMeals.includes(meal)}
                                            onChange={() => handleFormMealToggle(meal)}
                                            className="accent-emerald-600 w-4 h-4"
                                        />
                                        <span className="text-sm text-gray-700">{t(`mealTypes.${meal}`)}</span>
                                    </label>
                                ))}
                            </div>
                        </div>

                        <div className="pt-2 border-t border-gray-100 flex flex-col gap-2">
                            <TagSelector
                                selectedTagIds={selectedExcludedTagIds}
                                onChange={handleExcludedTagsChange}
                                label={t('dietProfile.setupExclusions')}
                                variant="danger"
                            />
                            <IngredientExclusionPicker
                                label={t('dietProfile.excludedIngredients')}
                                selected={excludedIngredients}
                                onAdd={handleAddIngredientExclusion}
                                onRemove={handleRemoveIngredientExclusion}
                            />
                            {exclusionError && <p className="text-red-500 text-xs">{exclusionError}</p>}
                            {exclusionStatus && (
                                <p className="text-emerald-600 text-xs font-semibold">{exclusionStatus}</p>
                            )}
                        </div>
                    </EditForm>
                </ModalFrame>
            )}

            {activeModal === 'gender' && (
                <ModalFrame title={t('dietProfile.editGender')} onClose={closeModal}>
                    <EditForm
                        onSubmit={submitWith({ gender: formGender }, t('dietProfile.genderUpdated'))}
                        onCancel={closeModal}
                        error={modalError}
                    >
                        <SelectField
                            label={t('dietProfile.rowGender')}
                            value={formGender}
                            onChange={setFormGender}
                            options={GENDERS}
                            prefix="gender"
                        />
                    </EditForm>
                </ModalFrame>
            )}

            {activeModal === 'height' && (
                <ModalFrame title={t('dietProfile.editHeight')} onClose={closeModal}>
                    <EditForm
                        onSubmit={submitWith({ heightCm: formHeight }, t('dietProfile.heightUpdated'))}
                        onCancel={closeModal}
                        error={modalError}
                    >
                        <label>
                            <span className="block text-gray-700 text-sm font-semibold mb-1">
                                {t('dietProfile.fieldHeight')}
                            </span>
                            <input
                                type="number"
                                min="100"
                                max="250"
                                value={formHeight}
                                onChange={(e) => setFormHeight(e.target.value)}
                                className={INPUT_CLASS}
                                required
                            />
                        </label>
                    </EditForm>
                </ModalFrame>
            )}

            {activeModal === 'weight' && (
                <ModalFrame title={t('dietProfile.editWeight')} onClose={closeModal}>
                    <EditForm
                        onSubmit={submitWith({ weightKg: formWeight }, t('dietProfile.weightUpdated'))}
                        onCancel={closeModal}
                        error={modalError}
                    >
                        <label>
                            <span className="block text-gray-700 text-sm font-semibold mb-1">
                                {t('dietProfile.fieldWeight')}
                            </span>
                            <input
                                type="number"
                                step="0.1"
                                min="1"
                                value={formWeight}
                                onChange={(e) => setFormWeight(e.target.value)}
                                className={INPUT_CLASS}
                                required
                            />
                        </label>
                    </EditForm>
                </ModalFrame>
            )}

            {activeModal === 'goal' && (
                <ModalFrame title={t('dietProfile.editGoal')} onClose={closeModal}>
                    <EditForm
                        onSubmit={submitWith({ dieteticGoal: formGoal }, t('dietProfile.goalUpdated'))}
                        onCancel={closeModal}
                        error={modalError}
                    >
                        <SelectField
                            label={t('dietProfile.rowGoal')}
                            value={formGoal}
                            onChange={setFormGoal}
                            options={GOALS}
                            prefix="goal"
                        />
                    </EditForm>
                </ModalFrame>
            )}

            {activeModal === 'activity' && (
                <ModalFrame title={t('dietProfile.editActivity')} onClose={closeModal}>
                    <EditForm
                        onSubmit={submitWith({ activityLevel: formActivity }, t('dietProfile.activityUpdated'))}
                        onCancel={closeModal}
                        error={modalError}
                    >
                        <SelectField
                            label={t('dietProfile.rowActivity')}
                            value={formActivity}
                            onChange={setFormActivity}
                            options={ACTIVITIES}
                            prefix="activity"
                        />
                    </EditForm>
                </ModalFrame>
            )}

            {activeModal === 'training' && (
                <ModalFrame title={t('dietProfile.editTraining')} onClose={closeModal}>
                    <EditForm
                        onSubmit={submitWith({ trainingQuantity: formTraining }, t('dietProfile.trainingUpdated'))}
                        onCancel={closeModal}
                        error={modalError}
                    >
                        <SelectField
                            label={t('dietProfile.fieldTraining')}
                            value={formTraining}
                            onChange={setFormTraining}
                            options={TRAININGS}
                            prefix="training"
                        />
                    </EditForm>
                </ModalFrame>
            )}

            {activeModal === 'meals' && (
                <ModalFrame title={t('dietProfile.editMeals')} onClose={closeModal}>
                    <EditForm
                        onSubmit={submitWith({ preferredMealTypes: formMeals }, t('dietProfile.mealsUpdated'))}
                        onCancel={closeModal}
                        error={modalError}
                    >
                        <div className="flex flex-col gap-2.5">
                            {MEAL_VALUES.map((meal) => (
                                <label
                                    key={meal}
                                    className="flex items-center gap-3 p-2.5 border border-gray-200 rounded-lg hover:bg-gray-50 cursor-pointer"
                                >
                                    <input
                                        type="checkbox"
                                        checked={formMeals.includes(meal)}
                                        onChange={() => handleFormMealToggle(meal)}
                                        className="accent-emerald-600 w-4 h-4"
                                    />
                                    <span className="text-sm font-medium text-gray-800">
                                        {t(`mealTypes.${meal}`)}
                                    </span>
                                </label>
                            ))}
                        </div>
                    </EditForm>
                </ModalFrame>
            )}

            {activeModal === 'exclusions' && (
                <ModalFrame
                    title={t('dietProfile.rowExclusions')}
                    onClose={closeModal}
                    panelClassName="max-w-lg max-h-[85vh] flex flex-col"
                >
                    <div className="p-6 overflow-y-auto flex flex-col gap-4">
                        <p className="text-sm text-gray-600">{t('dietProfile.exclusionsHint')}</p>

                        <TagSelector
                            selectedTagIds={selectedExcludedTagIds}
                            onChange={handleExcludedTagsChange}
                            label={t('dietProfile.excludedTags')}
                            variant="danger"
                        />

                        <div className="pt-3 border-t border-gray-100">
                            <IngredientExclusionPicker
                                label={t('dietProfile.excludedIngredients')}
                                selected={excludedIngredients}
                                onAdd={handleAddIngredientExclusion}
                                onRemove={handleRemoveIngredientExclusion}
                            />
                        </div>

                        {exclusionError && <p className="text-red-500 text-sm">{exclusionError}</p>}
                        {exclusionStatus && (
                            <p className="text-emerald-600 text-sm font-semibold">{exclusionStatus}</p>
                        )}

                        <div className="flex justify-end pt-2">
                            <button
                                type="button"
                                onClick={closeModal}
                                className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition cursor-pointer"
                            >
                                {t('dietProfile.done')}
                            </button>
                        </div>
                    </div>
                </ModalFrame>
            )}
        </div>
    );
}