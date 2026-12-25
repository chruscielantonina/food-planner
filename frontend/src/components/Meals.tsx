import { useState, useEffect, useContext, useMemo, useCallback } from 'react';
import { useTranslation } from 'react-i18next';
import axios from 'axios';
import axiosClient from '../api/axiosClient';
import { AuthContext } from '../context/AuthContext';
import type { Meal } from '../types/meal';
import TagSelector from './TagSelector';
import MealFormModal from './MealFormModal';
import MealVitamins from './MealVitamins';
import { localizedName } from '../utils/localizedName';

/** Group of meals shown on the list: all, favourites, own, public or, for administrators, shared by users. */
type ScopeFilter = 'all' | 'favorites' | 'mine' | 'public' | 'fromUsers';

/**
 * Formats a nutrition value for display.
 *
 * @param value - the number, or an empty value
 * @returns the number with at most one decimal place, or `0` when there is no value
 */
function formatNumber(value: number | null | undefined): string {
    if (value === null || value === undefined) return '0';
    return Number.isInteger(value) ? String(value) : String(Math.round(value * 10) / 10);
}

/**
 * Calculates the nutrition values of a meal from its ingredients.
 *
 * @param meal - the meal with its ingredients
 * @returns the values of the whole meal and of one portion
 */
function calcMealMacros(meal: Meal) {
    const totals = meal.ingredients.reduce(
        (acc, mi) => {
            const factor = mi.weightG / 100;
            acc.calories += (mi.ingredient.calories100g ?? 0) * factor;
            acc.protein += (mi.ingredient.protein100g ?? 0) * factor;
            acc.fats += (mi.ingredient.fats100g ?? 0) * factor;
            acc.carbs += (mi.ingredient.carbs100g ?? 0) * factor;
            acc.totalWeightG += mi.weightG;
            return acc;
        },
        { calories: 0, protein: 0, fats: 0, carbs: 0, totalWeightG: 0 }
    );

    const servings = Math.max(1, meal.defaultServings || 1);
    return {
        totals,
        perServing: {
            calories: totals.calories / servings,
            protein: totals.protein / servings,
            fats: totals.fats / servings,
            carbs: totals.carbs / servings,
        },
    };
}

/**
 * Page with the database of meals. The user can search and filter meals, see their details, mark favourites,
 * and add, edit, copy, publish or delete their own. Administrators can manage all meals, including those shared
 * by users.
 */
export default function Meals() {
    const { t, i18n } = useTranslation();
    const isEn = i18n.language.startsWith('en');
    const authContext = useContext(AuthContext);
    const isAdmin =
        authContext?.role === 'ADMIN' || authContext?.role === 'ROLE_ADMIN';
    /** Id of the logged-in user, used to find their own meals. */
    const currentUserId = authContext?.user?.id ?? null;

    const [meals, setMeals] = useState<Meal[]>([]);
    const [search, setSearch] = useState('');
    const [scope, setScope] = useState<ScopeFilter>('all');
    const [selectedTagIds, setSelectedTagIds] = useState<string[]>([]);
    /** True when meals that match the user's exclusions are left out. */
    const [filterExclusions, setFilterExclusions] = useState(false);
    const [showTagFilter, setShowTagFilter] = useState(false);

    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [successMsg, setSuccessMsg] = useState('');

    /** Meal whose details are shown. */
    const [selectedMeal, setSelectedMeal] = useState<Meal | null>(null);
    /** Shows the details for one portion or for the whole meal. */
    const [detailsMode, setDetailsMode] = useState<'serving' | 'total'>('serving');
    const [showCreateModal, setShowCreateModal] = useState(false);
    /** Meal opened in the edit form. */
    const [editingMeal, setEditingMeal] = useState<Meal | null>(null);
    /** Id of the meal whose deletion waits for confirmation. */
    const [deletingId, setDeletingId] = useState<string | null>(null);
    /** Id of the meal whose publishing waits for confirmation. */
    const [publishingId, setPublishingId] = useState<string | null>(null);
    /** Id of the meal whose favourite mark is being changed right now. */
    const [togglingFavoriteId, setTogglingFavoriteId] = useState<string | null>(null);

    /** Loads the meals that match the search text, tags and exclusions. */
    const fetchMeals = useCallback(
        async (query: string, tagIds: string[], exclusions: boolean) => {
            setLoading(true);
            setError('');
            try {
                const trimmed = query.trim();
                let data: Meal[];

                if (tagIds.length > 0 || exclusions) {
                    const params = new URLSearchParams();
                    tagIds.forEach((id) => params.append('tagIds', id));
                    params.append('filterExclusions', String(exclusions));
                    const response = await axiosClient.get<Meal[]>('/meals/filter', { params });
                    const query = trimmed.toLowerCase();
                    data = trimmed
                        ? response.data.filter(
                            (m) =>
                                m.name.toLowerCase().includes(query) ||
                                (m.nameEn?.toLowerCase().includes(query) ?? false)
                        )
                        : response.data;
                } else if (trimmed) {
                    const response = await axiosClient.get<Meal[]>('/meals/search', {
                        params: { name: trimmed },
                    });
                    data = response.data;
                } else {
                    const response = await axiosClient.get<Meal[]>('/meals');
                    data = response.data;
                }

                setMeals(data);
            } catch {
                setError(t('meals.loadError'));
            } finally {
                setLoading(false);
            }
        },
        [t]
    );

    /** Searches with a short delay, so a request is not sent after every typed letter. */
    useEffect(() => {
        const timer = setTimeout(() => {
            fetchMeals(search, selectedTagIds, filterExclusions);
        }, 250);

        return () => clearTimeout(timer);
    }, [search, selectedTagIds, filterExclusions, fetchMeals]);

    /** Checks if the meal belongs to the logged-in user. */
    const isOwner = (meal: Meal) =>
        Boolean(currentUserId && meal.userId === currentUserId);

    /** Meals from the chosen group, sorted by the displayed name. */
    const visibleMeals = useMemo(() => {
        return [...meals]
            .filter((meal) => {
                if (scope === 'favorites') return meal.isFavorite;
                if (scope === 'mine') return meal.userId === currentUserId;
                if (scope === 'public') return meal.isPublic;
                if (scope === 'fromUsers') return meal.isPublic && meal.userId !== currentUserId;
                return true;
            })
            .sort((a, b) =>
                localizedName(a.name, a.nameEn, isEn).localeCompare(
                    localizedName(b.name, b.nameEn, isEn)
                )
            );
    }, [meals, scope, currentUserId, isEn]);

    /** Updates the list after a meal is added or edited. */
    const handleSaved = (saved: Meal) => {
        const wasEdit = Boolean(editingMeal);
        setShowCreateModal(false);
        setEditingMeal(null);
        setError('');
        setSuccessMsg(wasEdit ? t('meals.updated') : t('meals.created'));

        setMeals((prev) =>
            wasEdit
                ? prev.map((m) => (m.id === saved.id ? saved : m))
                : [...prev, saved]
        );
        if (selectedMeal?.id === saved.id) {
            setSelectedMeal(saved);
        }
    };

    /** Adds a meal to the favourites or removes it from them. */
    const handleToggleFavorite = async (meal: Meal) => {
        if (togglingFavoriteId === meal.id) return;
        setTogglingFavoriteId(meal.id);
        setError('');
        try {
            const response = meal.isFavorite
                ? await axiosClient.delete<Meal>(`/meals/${meal.id}/favorite`)
                : await axiosClient.post<Meal>(`/meals/${meal.id}/favorite`);
            const updated = response.data;
            setMeals((prev) => prev.map((m) => (m.id === meal.id ? updated : m)));
            if (selectedMeal?.id === meal.id) {
                setSelectedMeal(updated);
            }
        } catch {
            setError(t('meals.favoriteError'));
        } finally {
            setTogglingFavoriteId(null);
        }
    };

    /** Shares a meal with all users. */
    const handlePublish = async (id: string) => {
        setError('');
        setSuccessMsg('');
        try {
            const response = await axiosClient.patch<Meal>(`/meals/${id}/publish`);
            setPublishingId(null);
            setMeals((prev) => prev.map((m) => (m.id === id ? response.data : m)));
            if (selectedMeal?.id === id) {
                setSelectedMeal(response.data);
            }
            setSuccessMsg(t('meals.publishedSuccess'));
        } catch (err) {
            setPublishingId(null);
            if (axios.isAxiosError(err) && err.response?.status === 403) {
                setError(t('meals.forbiddenError'));
            } else {
                setError(t('meals.publishError'));
            }
        }
    };

    /** Deletes a meal; a meal that is still in use cannot be deleted. */
    const handleDelete = async (id: string) => {
        setError('');
        setSuccessMsg('');
        try {
            await axiosClient.delete(`/meals/${id}`);
            setDeletingId(null);
            setSelectedMeal((prev) => (prev?.id === id ? null : prev));
            setMeals((prev) => prev.filter((m) => m.id !== id));
            setSuccessMsg(t('meals.deleted'));
        } catch (err) {
            setDeletingId(null);
            if (axios.isAxiosError(err) && err.response?.status === 403) {
                setError(t('meals.forbiddenError'));
            } else if (axios.isAxiosError(err) && err.response?.status === 409) {
                setError(t('meals.deleteConflict'));
            } else {
                setError(t('meals.deleteError'));
            }
        }
    };

    /** Creates the user's own copy of a meal and opens it in the edit form. */
    const handleClone = async (id: string) => {
        setError('');
        setSuccessMsg('');
        try {
            const response = await axiosClient.post<Meal>(`/meals/${id}/clone`);
            const cloned = response.data;
            setMeals((prev) => [...prev, cloned]);
            setSelectedMeal(null);
            setEditingMeal(cloned);
            setSuccessMsg(t('meals.clonedSuccess'));
        } catch {
            setError(t('meals.cloneError'));
        }
    };

    /** True when any filter or search text is set. */
    const hasActiveFilters =
        scope !== 'all' || selectedTagIds.length > 0 || filterExclusions || search.trim() !== '';

    /** Clears the search text and all filters. */
    const clearFilters = () => {
        setSearch('');
        setScope('all');
        setSelectedTagIds([]);
        setFilterExclusions(false);
    };

    /** Groups of meals available to the current user. */
    const scopeTabs: ScopeFilter[] = isAdmin
        ? ['all', 'mine', 'fromUsers']
        : ['all', 'favorites', 'mine', 'public'];

    /** Nutrition values of the selected meal. */
    const selectedStats = selectedMeal ? calcMealMacros(selectedMeal) : null;
    /** Nutrition values shown in the details, for one portion or the whole meal. */
    const displayedStats =
        selectedStats && detailsMode === 'total'
            ? selectedStats.totals
            : selectedStats?.perServing;

    return (
        <div className="max-w-3xl mx-auto mt-10 mb-10 p-6 bg-white rounded-lg shadow-md flex flex-col gap-5">
            <div className="flex items-center justify-between gap-4">
                <h2 className="text-2xl font-bold text-emerald-600">{t('meals.title')}</h2>
                <button
                    type="button"
                    onClick={() => {
                        setError('');
                        setSuccessMsg('');
                        setShowCreateModal(true);
                    }}
                    className="bg-emerald-600 text-white font-bold px-4 py-2 rounded hover:bg-emerald-700 transition text-sm cursor-pointer"
                >
                    + {t('meals.add')}
                </button>
            </div>

            {error && <p className="text-red-500 text-sm">{error}</p>}
            {successMsg && <p className="text-emerald-600 text-sm font-bold">{successMsg}</p>}

            <input
                type="text"
                placeholder={t('meals.searchPlaceholder')}
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                className="w-full border border-gray-300 p-2 rounded text-sm focus:outline-none focus:border-emerald-500"
            />

            <div className="flex flex-col gap-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex flex-wrap gap-2">
                        {scopeTabs.map((s) => (
                            <button
                                key={s}
                                type="button"
                                onClick={() => setScope(s)}
                                className={`px-3 py-1.5 rounded text-xs font-semibold transition cursor-pointer ${
                                    scope === s
                                        ? 'bg-emerald-600 text-white'
                                        : 'bg-gray-100 text-gray-700 hover:bg-gray-200'
                                }`}
                            >
                                {s === 'favorites' ? `♥ ${t(`meals.scope.${s}`)}` : t(`meals.scope.${s}`)}
                            </button>
                        ))}
                    </div>

                    <div className="flex flex-wrap items-center gap-3">
                        <button
                            type="button"
                            onClick={() => setShowTagFilter((prev) => !prev)}
                            className={`px-3 py-1.5 rounded text-xs font-semibold border transition cursor-pointer ${
                                selectedTagIds.length > 0 || showTagFilter
                                    ? 'bg-emerald-50 border-emerald-400 text-emerald-700'
                                    : 'bg-white border-gray-300 text-gray-700 hover:border-emerald-400'
                            }`}
                        >
                            {t('meals.filterByTags')}
                            {selectedTagIds.length > 0 ? ` (${selectedTagIds.length})` : ''}
                        </button>

                        {!isAdmin && (
                            <label className="inline-flex items-center gap-1.5 text-xs text-gray-700 cursor-pointer select-none">
                                <input
                                    type="checkbox"
                                    checked={filterExclusions}
                                    onChange={(e) => setFilterExclusions(e.target.checked)}
                                    className="accent-emerald-600"
                                />
                                {t('meals.hideExcluded')}
                            </label>
                        )}

                        {hasActiveFilters && (
                            <button
                                type="button"
                                onClick={clearFilters}
                                className="text-xs text-gray-500 hover:text-gray-800 underline cursor-pointer"
                            >
                                {t('meals.clearFilters')}
                            </button>
                        )}
                    </div>
                </div>

                {showTagFilter && (
                    <div className="p-3 bg-gray-50 border border-gray-200 rounded-lg">
                        <TagSelector
                            selectedTagIds={selectedTagIds}
                            onChange={setSelectedTagIds}
                            label={t('meals.filterByTags')}
                        />
                    </div>
                )}
            </div>

            <div className="flex flex-col divide-y divide-gray-200 border border-gray-200 rounded">
                {loading ? (
                    <p className="p-4 text-gray-500 text-sm text-center">{t('common.loading')}</p>
                ) : visibleMeals.length === 0 ? (
                    <p className="p-4 text-gray-500 text-sm text-center">{t('meals.empty')}</p>
                ) : (
                    visibleMeals.map((meal) => {
                        const { perServing } = calcMealMacros(meal);
                        const owner = isOwner(meal);
                        const canModify = owner || isAdmin;
                        const canPublish = owner && !meal.isPublic;

                        return (
                            <div
                                key={meal.id}
                                onClick={() => {
                                    setDetailsMode('serving');
                                    setSelectedMeal(meal);
                                }}
                                className="p-3.5 flex flex-col sm:flex-row sm:items-center justify-between gap-3 cursor-pointer hover:bg-gray-50 transition"
                            >
                                <div className="flex items-start gap-2.5 min-w-0">
                                    {!isAdmin && (
                                        <button
                                            type="button"
                                            disabled={togglingFavoriteId === meal.id}
                                            onClick={(e) => {
                                                e.stopPropagation();
                                                handleToggleFavorite(meal);
                                            }}
                                            title={
                                                meal.isFavorite
                                                    ? t('meals.removeFavorite')
                                                    : t('meals.addFavorite')
                                            }
                                            aria-label={
                                                meal.isFavorite
                                                    ? t('meals.removeFavorite')
                                                    : t('meals.addFavorite')
                                            }
                                            className={`text-lg leading-none mt-0.5 transition cursor-pointer disabled:opacity-50 ${
                                                meal.isFavorite
                                                    ? 'text-rose-500 hover:text-rose-600'
                                                    : 'text-gray-300 hover:text-rose-400'
                                            }`}
                                        >
                                            {meal.isFavorite ? '♥' : '♡'}
                                        </button>
                                    )}

                                    <div className="flex flex-col gap-1.5 min-w-0">
                                        <div className="flex flex-wrap items-center gap-2">
                                            <span className="font-medium text-gray-800">
                                                {localizedName(meal.name, meal.nameEn, isEn)}
                                            </span>
                                            {meal.isPublic ? (
                                                <span className="text-xs px-2 py-0.5 rounded-full bg-emerald-100 text-emerald-800 font-semibold">
                                                    {t('meals.publicBadge')}
                                                </span>
                                            ) : (
                                                <span className="text-xs px-2 py-0.5 rounded-full bg-gray-100 text-gray-600 font-semibold">
                                                    {t('meals.privateBadge')}
                                                </span>
                                            )}
                                            {meal.parentMealId && (
                                                <span className="text-xs px-2 py-0.5 rounded-full bg-blue-100 text-blue-700 font-semibold">
                                                    {t('meals.variantBadge')}
                                                </span>
                                            )}
                                        </div>

                                        <div className="text-xs text-gray-600">
                                            <span className="font-semibold text-emerald-700">
                                                {formatNumber(perServing.calories)} kcal
                                            </span>{' '}
                                            / {t('meals.servingShort')} ({meal.defaultServings}{' '}
                                            {t('meals.servingsUnit')}) · {t('macros.proteinShort')}:{' '}
                                            {formatNumber(perServing.protein)}g ·{' '}
                                            {t('macros.fatShort')}: {formatNumber(perServing.fats)}g ·{' '}
                                            {t('macros.carbsShort')}: {formatNumber(perServing.carbs)}g
                                        </div>

                                        {meal.tags.length > 0 && (
                                            <div className="flex flex-wrap gap-1.5">
                                                {meal.tags.map((tag) => (
                                                    <span
                                                        key={tag.id}
                                                        className="text-xs px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700 border border-emerald-200"
                                                    >
                                                        #{localizedName(tag.name, tag.nameEn, isEn)}
                                                    </span>
                                                ))}
                                            </div>
                                        )}
                                    </div>
                                </div>

                                <div
                                    onClick={(e) => e.stopPropagation()}
                                    className="flex flex-wrap items-center gap-3 self-end sm:self-center shrink-0"
                                >
                                    {deletingId === meal.id ? (
                                        <>
                                            <span className="text-xs text-red-600 font-semibold">
                                                {t('meals.confirmDelete')}
                                            </span>
                                            <button
                                                type="button"
                                                onClick={() => handleDelete(meal.id)}
                                                className="bg-red-600 text-white text-sm px-3 py-1 rounded hover:bg-red-700 transition cursor-pointer"
                                            >
                                                {t('tags.yes')}
                                            </button>
                                            <button
                                                type="button"
                                                onClick={() => setDeletingId(null)}
                                                className="bg-gray-200 text-gray-700 text-sm px-3 py-1 rounded hover:bg-gray-300 transition cursor-pointer"
                                            >
                                                {t('tags.no')}
                                            </button>
                                        </>
                                    ) : publishingId === meal.id ? (
                                        <>
                                            <span className="text-xs text-blue-700 font-semibold">
                                                {t('meals.confirmPublish')}
                                            </span>
                                            <button
                                                type="button"
                                                onClick={() => handlePublish(meal.id)}
                                                className="bg-blue-600 text-white text-sm px-3 py-1 rounded hover:bg-blue-700 transition cursor-pointer"
                                            >
                                                {t('tags.yes')}
                                            </button>
                                            <button
                                                type="button"
                                                onClick={() => setPublishingId(null)}
                                                className="bg-gray-200 text-gray-700 text-sm px-3 py-1 rounded hover:bg-gray-300 transition cursor-pointer"
                                            >
                                                {t('tags.no')}
                                            </button>
                                        </>
                                    ) : (
                                        <>
                                            {!isAdmin && (
                                                <button
                                                    type="button"
                                                    onClick={() => handleClone(meal.id)}
                                                    className="text-sm text-indigo-600 hover:underline font-medium cursor-pointer"
                                                >
                                                    {t('meals.createVariant')}
                                                </button>
                                            )}

                                            {canPublish && (
                                                <button
                                                    type="button"
                                                    onClick={() => {
                                                        setDeletingId(null);
                                                        setPublishingId(meal.id);
                                                    }}
                                                    className="text-sm text-blue-600 hover:underline font-medium cursor-pointer"
                                                >
                                                    {t('meals.publish')}
                                                </button>
                                            )}

                                            {canModify && (
                                                <button
                                                    type="button"
                                                    onClick={() => {
                                                        setDeletingId(null);
                                                        setPublishingId(null);
                                                        setError('');
                                                        setSuccessMsg('');
                                                        setEditingMeal(meal);
                                                    }}
                                                    className="text-sm text-emerald-700 hover:underline font-medium cursor-pointer"
                                                >
                                                    {t('meals.edit')}
                                                </button>
                                            )}

                                            {canModify && (
                                                <button
                                                    type="button"
                                                    onClick={() => {
                                                        setPublishingId(null);
                                                        setDeletingId(meal.id);
                                                    }}
                                                    className="text-sm text-red-600 hover:underline font-medium cursor-pointer"
                                                >
                                                    {t('meals.delete')}
                                                </button>
                                            )}
                                        </>
                                    )}
                                </div>
                            </div>
                        );
                    })
                )}
            </div>

            {selectedMeal && displayedStats && (
                <div
                    onClick={() => setSelectedMeal(null)}
                    className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4"
                >
                    <div
                        onClick={(e) => e.stopPropagation()}
                        className="bg-white rounded-xl shadow-xl w-full max-w-xl h-[540px] max-h-[85vh] flex flex-col overflow-hidden"
                    >
                        <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between gap-3 shrink-0">
                            <div className="flex flex-wrap items-center gap-2">
                                {!isAdmin && (
                                    <button
                                        type="button"
                                        disabled={togglingFavoriteId === selectedMeal.id}
                                        onClick={() => handleToggleFavorite(selectedMeal)}
                                        title={
                                            selectedMeal.isFavorite
                                                ? t('meals.removeFavorite')
                                                : t('meals.addFavorite')
                                        }
                                        className={`text-xl leading-none transition cursor-pointer ${
                                            selectedMeal.isFavorite
                                                ? 'text-rose-500 hover:text-rose-600'
                                                : 'text-gray-300 hover:text-rose-400'
                                        }`}
                                    >
                                        {selectedMeal.isFavorite ? '♥' : '♡'}
                                    </button>
                                )}
                                <h3 className="text-xl font-bold text-gray-800">
                                    {localizedName(selectedMeal.name, selectedMeal.nameEn, isEn)}
                                </h3>
                                {selectedMeal.isPublic ? (
                                    <span className="text-xs px-2.5 py-0.5 rounded-full bg-emerald-100 text-emerald-800 font-semibold">
                                        {t('meals.publicBadge')}
                                    </span>
                                ) : (
                                    <span className="text-xs px-2.5 py-0.5 rounded-full bg-gray-100 text-gray-600 font-semibold">
                                        {t('meals.privateBadge')}
                                    </span>
                                )}
                                {selectedMeal.parentMealId && (
                                    <span className="text-xs px-2.5 py-0.5 rounded-full bg-blue-100 text-blue-700 font-semibold">
                                        {t('meals.variantBadge')}
                                    </span>
                                )}
                            </div>
                            <button
                                type="button"
                                onClick={() => setSelectedMeal(null)}
                                aria-label={t('common.cancel')}
                                className="text-gray-400 hover:text-gray-700 text-2xl leading-none px-2 cursor-pointer"
                            >
                                ×
                            </button>
                        </div>

                        <div className="px-6 py-5 flex-1 overflow-y-auto flex flex-col gap-5 text-sm">
                            <div>
                                <div className="flex items-center justify-between gap-2 mb-3">
                                    <span className="text-xs font-bold text-gray-500 uppercase tracking-wide">
                                        {detailsMode === 'serving'
                                            ? t('meals.perServing')
                                            : t('meals.totalMeal', {
                                                count: selectedMeal.defaultServings,
                                            })}
                                    </span>
                                    {selectedMeal.defaultServings > 1 && (
                                        <div className="flex gap-1 bg-gray-100 p-0.5 rounded-md text-xs">
                                            <button
                                                type="button"
                                                onClick={() => setDetailsMode('serving')}
                                                className={`px-2.5 py-1 rounded transition cursor-pointer ${
                                                    detailsMode === 'serving'
                                                        ? 'bg-white text-emerald-700 font-semibold shadow-sm'
                                                        : 'text-gray-600'
                                                }`}
                                            >
                                                1 {t('meals.servingShort')}
                                            </button>
                                            <button
                                                type="button"
                                                onClick={() => setDetailsMode('total')}
                                                className={`px-2.5 py-1 rounded transition cursor-pointer ${
                                                    detailsMode === 'total'
                                                        ? 'bg-white text-emerald-700 font-semibold shadow-sm'
                                                        : 'text-gray-600'
                                                }`}
                                            >
                                                {selectedMeal.defaultServings}{' '}
                                                {t('meals.servingsUnit')}
                                            </button>
                                        </div>
                                    )}
                                </div>

                                <div className="grid grid-cols-4 gap-3 text-center">
                                    <div className="bg-emerald-50 rounded-lg p-3">
                                        <div className="text-xs text-gray-500 mb-0.5">
                                            {t('ingredients.calories')}
                                        </div>
                                        <div className="text-base font-bold text-emerald-700">
                                            {formatNumber(displayedStats.calories)} kcal
                                        </div>
                                    </div>
                                    <div className="bg-gray-50 rounded-lg p-3">
                                        <div className="text-xs text-gray-500 mb-0.5">
                                            {t('ingredients.protein')}
                                        </div>
                                        <div className="text-base font-semibold text-gray-800">
                                            {formatNumber(displayedStats.protein)}g
                                        </div>
                                    </div>
                                    <div className="bg-gray-50 rounded-lg p-3">
                                        <div className="text-xs text-gray-500 mb-0.5">
                                            {t('ingredients.fats')}
                                        </div>
                                        <div className="text-base font-semibold text-gray-800">
                                            {formatNumber(displayedStats.fats)}g
                                        </div>
                                    </div>
                                    <div className="bg-gray-50 rounded-lg p-3">
                                        <div className="text-xs text-gray-500 mb-0.5">
                                            {t('ingredients.carbs')}
                                        </div>
                                        <div className="text-base font-semibold text-gray-800">
                                            {formatNumber(displayedStats.carbs)}g
                                        </div>
                                    </div>
                                </div>
                            </div>

                            <MealVitamins
                                meal={selectedMeal}
                                portions={detailsMode === 'total' ? selectedMeal.defaultServings : 1}
                            />

                            {selectedMeal.leadingIngredientName && (
                                <div className="border-t border-gray-100 pt-4 flex items-center justify-between text-sm">
                                    <span className="font-semibold text-gray-600">
                                        {t('meals.leadingIngredient')}
                                    </span>
                                    <span className="text-gray-800 font-medium">
                                        ★{' '}
                                        {isEn && selectedMeal.leadingIngredientNameEn
                                            ? selectedMeal.leadingIngredientNameEn
                                            : selectedMeal.leadingIngredientName}
                                    </span>
                                </div>
                            )}

                            <div className="border-t border-gray-100 pt-4">
                                <div className="text-xs font-bold text-gray-500 uppercase tracking-wide mb-2">
                                    {t('meals.ingredientsLabel')} ({selectedMeal.ingredients.length})
                                </div>
                                {selectedMeal.ingredients.length === 0 ? (
                                    <p className="text-sm italic text-gray-400">
                                        {t('meals.noIngredientsSelected')}
                                    </p>
                                ) : (
                                    <div className="flex flex-col divide-y divide-gray-100 border border-gray-200 rounded-lg">
                                        {selectedMeal.ingredients.map((mi) => {
                                            const ingName =
                                                isEn && mi.ingredient.nameEn
                                                    ? mi.ingredient.nameEn
                                                    : mi.ingredient.name;
                                            const kcal =
                                                ((mi.ingredient.calories100g ?? 0) * mi.weightG) /
                                                100;
                                            return (
                                                <div
                                                    key={mi.id}
                                                    className="px-3.5 py-2.5 flex items-center justify-between gap-2 text-sm"
                                                >
                                                    <span className="text-gray-700">
                                                        {ingName}
                                                        {mi.ingredient.brand && (
                                                            <span className="text-gray-400 ml-1">
                                                                ({mi.ingredient.brand})
                                                            </span>
                                                        )}
                                                    </span>
                                                    <span className="text-gray-800 font-medium shrink-0">
                                                        {formatNumber(mi.weightG)}g ·{' '}
                                                        <span className="text-emerald-700">
                                                            {formatNumber(kcal)} kcal
                                                        </span>
                                                    </span>
                                                </div>
                                            );
                                        })}
                                    </div>
                                )}
                            </div>

                            <div className="border-t border-gray-100 pt-4">
                                <div className="text-xs font-bold text-gray-500 uppercase tracking-wide mb-2">
                                    {t('meals.recipeLabel')}
                                </div>
                                {(selectedMeal.recipeSteps ?? []).length === 0 ? (
                                    <p className="text-sm italic text-gray-400">
                                        {t('meals.noRecipe')}
                                    </p>
                                ) : (
                                    <ol className="flex flex-col gap-3">
                                        {selectedMeal.recipeSteps.map((step, index) => (
                                            <li key={index} className="flex gap-3">
                                                <span className="w-6 h-6 shrink-0 rounded-full bg-emerald-600 text-white text-xs font-bold flex items-center justify-center">
                                                    {index + 1}
                                                </span>
                                                <p className="text-gray-700 leading-relaxed whitespace-pre-line pt-0.5">
                                                    {step}
                                                </p>
                                            </li>
                                        ))}
                                    </ol>
                                )}
                            </div>

                            {selectedMeal.tags.length > 0 && (
                                <div className="border-t border-gray-100 pt-4">
                                    <div className="text-xs font-bold text-gray-500 uppercase tracking-wide mb-2">
                                        {t('meals.tagsLabel')}
                                    </div>
                                    <div className="flex flex-wrap gap-2">
                                        {selectedMeal.tags.map((tag) => (
                                            <span
                                                key={tag.id}
                                                className="text-xs px-3 py-1 rounded-full bg-emerald-50 text-emerald-700 border border-emerald-200 font-medium"
                                            >
                                                #{localizedName(tag.name, tag.nameEn, isEn)}
                                            </span>
                                        ))}
                                    </div>
                                </div>
                            )}
                        </div>
                    </div>
                </div>
            )}

            {showCreateModal && (
                <MealFormModal
                    onClose={() => setShowCreateModal(false)}
                    onSaved={handleSaved}
                />
            )}

            {editingMeal && (
                <MealFormModal
                    meal={editingMeal}
                    onClose={() => setEditingMeal(null)}
                    onSaved={handleSaved}
                />
            )}
        </div>
    );
}