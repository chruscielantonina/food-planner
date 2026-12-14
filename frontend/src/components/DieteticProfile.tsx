import { useState, useEffect, useMemo, type ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import axios from 'axios';
import axiosClient from '../api/axiosClient';
import TagSelector from './TagSelector';
import { localizedName } from '../utils/localizedName';
import type { Ingredient } from '../types/ingredient';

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
    ingredientNameEn?: string | null;
    tagId: string | null;
    tagName: string | null;
    tagNameEn?: string | null;
}

interface ProfileValues {
    gender: string;
    dieteticGoal: string;
    heightCm: string;
    weightKg: string;
    activityLevel: string;
    trainingQuantity: string;
    preferredMealTypes: string[];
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

const GENDERS = ['FEMALE', 'MALE'];
const GOALS = ['LOSE_WEIGHT', 'MAINTAIN', 'GAIN_WEIGHT'];
const ACTIVITIES = ['SEDENTARY', 'LIGHT', 'MODERATE', 'HIGH', 'VERY_HIGH'];
const TRAININGS = ['NONE', 'ONE_TO_TWO', 'THREE_TO_FOUR', 'FIVE_PLUS'];
const MEAL_VALUES = ['BREAKFAST', 'SECOND_BREAKFAST', 'LUNCH', 'SNACK', 'DINNER'];

const MAX_INGREDIENT_RESULTS = 8;

const INPUT_CLASS =
    'w-full border border-gray-300 p-2.5 rounded-lg text-sm focus:outline-none focus:border-emerald-500';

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

interface SummaryRowProps {
    icon: ReactNode;
    title: string;
    value: string;
    onClick: () => void;
    disabled?: boolean;
    shape?: string;
    hoverBorder?: string;
}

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

interface ModalFrameProps {
    title: string;
    onClose: () => void;
    panelClassName?: string;
    children: ReactNode;
}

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

interface EditFormProps {
    onSubmit: (e: React.FormEvent) => void;
    onCancel: () => void;
    error: string;
    submitLabel?: string;
    className?: string;
    children: ReactNode;
}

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

interface SelectFieldProps {
    label: string;
    value: string;
    onChange: (value: string) => void;
    options: string[];
    prefix: string;
}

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

interface IngredientExclusionPickerProps {
    label: string;
    exclusions: UserExclusionResponse[];
    onAdd: (ingredientId: string) => void;
    onRemove: (exclusion: UserExclusionResponse) => void;
}

/**
 * Search field for excluding single ingredients (e.g. chicken) in addition to whole tags.
 * Excluded ingredients are shown as removable chips above the search results.
 */
function IngredientExclusionPicker({ label, exclusions, onAdd, onRemove }: IngredientExclusionPickerProps) {
    const { t, i18n } = useTranslation();
    const isEn = i18n.language.startsWith('en');

    const [ingredients, setIngredients] = useState<Ingredient[]>([]);
    const [loading, setLoading] = useState(true);
    const [loadError, setLoadError] = useState('');
    const [search, setSearch] = useState('');

    useEffect(() => {
        const fetchIngredients = async () => {
            try {
                const response = await axiosClient.get<Ingredient[]>('/ingredients');
                setIngredients(response.data);
            } catch {
                setLoadError(t('dietProfile.ingredientsLoadError'));
            } finally {
                setLoading(false);
            }
        };

        fetchIngredients();
    }, [t]);

    const excludedIds = useMemo(
        () => new Set(exclusions.map((e) => e.ingredientId).filter((id): id is string => id !== null)),
        [exclusions]
    );

    const results = useMemo(() => {
        const query = search.trim().toLowerCase();
        if (!query) return [];
        return ingredients
            .filter(
                (ing) =>
                    !excludedIds.has(ing.id) &&
                    (ing.name.toLowerCase().includes(query) ||
                        (ing.nameEn?.toLowerCase().includes(query) ?? false) ||
                        (ing.brand?.toLowerCase().includes(query) ?? false))
            )
            // Verified ingredients first, like in other ingredient searches
            .sort((a, b) => Number(b.verified) - Number(a.verified))
            .slice(0, MAX_INGREDIENT_RESULTS);
    }, [ingredients, excludedIds, search]);

    const handleAdd = (ingredientId: string) => {
        onAdd(ingredientId);
        setSearch('');
    };

    return (
        <div className="flex flex-col gap-2">
            <span className="block text-gray-700 text-sm font-semibold">{label}</span>

            {exclusions.length > 0 && (
                <div className="flex flex-wrap gap-2">
                    {exclusions.map((exclusion) => (
                        <span
                            key={exclusion.id}
                            className="inline-flex items-center gap-1 text-xs font-semibold px-2.5 py-1 rounded-full bg-red-100 text-red-700"
                        >
                            {localizedName(exclusion.ingredientName ?? '', exclusion.ingredientNameEn, isEn)}
                            <button
                                type="button"
                                onClick={() => onRemove(exclusion)}
                                aria-label={t('dietProfile.removeExclusion')}
                                className="text-red-500 hover:text-red-800 leading-none cursor-pointer"
                            >
                                ×
                            </button>
                        </span>
                    ))}
                </div>
            )}

            <input
                type="text"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder={t('dietProfile.searchIngredientPlaceholder')}
                disabled={loading || Boolean(loadError)}
                className={INPUT_CLASS}
            />

            {loadError && <p className="text-red-500 text-xs">{loadError}</p>}

            {search.trim() !== '' && !loading && !loadError && (
                <div className="max-h-48 overflow-y-auto border border-gray-200 rounded-lg divide-y divide-gray-100">
                    {results.length === 0 ? (
                        <p className="p-3 text-xs text-gray-400 text-center">{t('addEntry.noIngredients')}</p>
                    ) : (
                        results.map((ing) => (
                            <button
                                key={ing.id}
                                type="button"
                                onClick={() => handleAdd(ing.id)}
                                className="w-full text-left px-3 py-2 text-sm flex items-center justify-between gap-2 hover:bg-red-50 transition cursor-pointer"
                            >
                                <span className="truncate text-gray-700">
                                    {localizedName(ing.name, ing.nameEn, isEn)}
                                    {ing.brand && (
                                        <span className="text-xs text-gray-500"> ({ing.brand})</span>
                                    )}
                                </span>
                                <span className="text-xs font-semibold text-red-600 shrink-0">
                                    + {t('dietProfile.excludeAction')}
                                </span>
                            </button>
                        ))
                    )}
                </div>
            )}
        </div>
    );
}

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

    const [exclusions, setExclusions] = useState<UserExclusionResponse[]>([]);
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

    const closeModal = () => setActiveModal(null);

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

    // Saves the current profile with the given fields overridden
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

    const handleFormMealToggle = (meal: string) => {
        setFormMeals((prev) =>
            prev.includes(meal) ? prev.filter((m) => m !== meal) : [...prev, meal]
        );
    };

    const tagExclusions = exclusions.filter((e) => e.tagId !== null);
    const ingredientExclusions = exclusions.filter((e) => e.ingredientId !== null);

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

    const handleAddIngredientExclusion = async (ingredientId: string) => {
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

    const handleRemoveExclusion = async (exclusion: UserExclusionResponse) => {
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

    const formattedMeals =
        preferredMealTypes.length > 0
            ? MEAL_VALUES.filter((m) => preferredMealTypes.includes(m))
                .map((m) => t(`mealTypes.${m}`))
                .join(', ')
            : t('dietProfile.noneSelected');

    const formattedTargets =
        profileResult && profileResult.targetCalories
            ? `${profileResult.targetCalories} kcal · ${t('macros.proteinShort')}: ${Math.round(profileResult.targetProteinG ?? 0)}g · ${t('macros.fatShort')}: ${Math.round(profileResult.targetFatsG ?? 0)}g · ${t('macros.carbsShort')}: ${Math.round(profileResult.targetCarbsG ?? 0)}g`
            : t('dietProfile.notCalculated');

    // Tags first, then single ingredients
    const exclusionNames = [
        ...tagExclusions
            .filter((e) => e.tagName)
            .map((e) => localizedName(e.tagName as string, e.tagNameEn, isEn)),
        ...ingredientExclusions
            .filter((e) => e.ingredientName)
            .map((e) => localizedName(e.ingredientName as string, e.ingredientNameEn, isEn)),
    ];
    const formattedExclusions =
        exclusionNames.length > 0 ? exclusionNames.join(', ') : t('dietProfile.noExclusions');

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
                                exclusions={ingredientExclusions}
                                onAdd={handleAddIngredientExclusion}
                                onRemove={handleRemoveExclusion}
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
                                exclusions={ingredientExclusions}
                                onAdd={handleAddIngredientExclusion}
                                onRemove={handleRemoveExclusion}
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