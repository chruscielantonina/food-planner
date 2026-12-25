import { useState, useEffect, useContext, useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import axios from 'axios';
import axiosClient from '../api/axiosClient';
import { AuthContext } from '../context/AuthContext';
import type { Ingredient } from '../types/ingredient';
import IngredientFormModal from './IngredientFormModal';
import { matchesIngredientQuery } from '../utils/ingredientSearch';

/**
 * View of the list. Users see all visible ingredients or only their own; administrators see all visible,
 * unverified or hidden ones.
 */
type ListView = 'all' | 'mine' | 'unverified' | 'hidden';
/** Views available to regular users. */
const USER_VIEWS: ListView[] = ['all', 'mine'];
/** Views available to administrators. */
const ADMIN_VIEWS: ListView[] = ['all', 'unverified', 'hidden'];

/**
 * Sorts ingredients alphabetically by the displayed name.
 *
 * @param list - the ingredients to sort
 * @param isEn - true when the interface is in English
 * @param verifiedFirst - true to put verified ingredients first, as in search results
 * @returns a new, sorted list
 */
function sortIngredients(list: Ingredient[], isEn: boolean, verifiedFirst: boolean): Ingredient[] {
    return [...list].sort((a, b) => {
        if (verifiedFirst && a.verified !== b.verified) {
            return Number(b.verified) - Number(a.verified);
        }
        const nameA = isEn && a.nameEn ? a.nameEn : a.name;
        const nameB = isEn && b.nameEn ? b.nameEn : b.name;
        return nameA.localeCompare(nameB);
    });
}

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
 * Page with the shared database of ingredients. Users can search it, see the details of an ingredient, add new
 * ones, edit those that are not verified and hide their own. Administrators additionally verify ingredients,
 * hide any of them and restore the hidden ones.
 */
export default function Ingredients() {
    const { t, i18n } = useTranslation();
    const isEn = i18n.language.startsWith('en');
    const authContext = useContext(AuthContext);
    const isAdmin =
        authContext?.role === 'ADMIN' || authContext?.role === 'ROLE_ADMIN';
    /** Id of the logged-in user, used to find their own ingredients. */
    const currentUserId = authContext?.user?.id ?? null;

    const [ingredients, setIngredients] = useState<Ingredient[]>([]);
    const [search, setSearch] = useState('');
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [successMsg, setSuccessMsg] = useState('');

    /** Ingredient whose details are shown. */
    const [selectedIngredient, setSelectedIngredient] = useState<Ingredient | null>(null);
    const [showCreateModal, setShowCreateModal] = useState(false);
    /** Ingredient opened in the edit form. */
    const [editingIngredient, setEditingIngredient] = useState<Ingredient | null>(null);
    /** Id of the ingredient whose hiding waits for confirmation. */
    const [hidingId, setHidingId] = useState<string | null>(null);
    /** View chosen by the user. */
    const [view, setView] = useState<ListView>('all');
    /** Hidden ingredients, loaded only for administrators. */
    const [hiddenIngredients, setHiddenIngredients] = useState<Ingredient[]>([]);

    /** Loads all ingredients, or only those that match the search text. */
    const fetchIngredients = async (query: string) => {
        setLoading(true);
        setError('');
        try {
            const trimmed = query.trim();
            const response = trimmed
                ? await axiosClient.get<Ingredient[]>('/ingredients/search', {
                    params: { name: trimmed },
                })
                : await axiosClient.get<Ingredient[]>('/ingredients');

            setIngredients(response.data);
        } catch {
            setError(t('ingredients.loadError'));
        } finally {
            setLoading(false);
        }
    };

    /** Searches with a short delay, so a request is not sent after every typed letter. */
    useEffect(() => {
        const timer = setTimeout(() => {
            fetchIngredients(search);
        }, 250);

        return () => clearTimeout(timer);
    }, [search]);

    /** Loads the hidden ingredients for an administrator. */
    useEffect(() => {
        if (!isAdmin) return;
        const loadHiddenIngredients = async () => {
            try {
                const response = await axiosClient.get<Ingredient[]>('/ingredients/hidden');
                setHiddenIngredients(response.data);
            } catch {
                setError(t('ingredients.loadError'));
            }
        };
        loadHiddenIngredients();
    }, [isAdmin, t]);

    /** True when the search field is not empty. */
    const isSearching = search.trim() !== '';

    /** Loaded ingredients in display order. */
    const sortedIngredients = useMemo(
        () => sortIngredients(ingredients, isEn, isSearching),
        [ingredients, isEn, isSearching]
    );

    /** Ingredients that wait for verification. */
    const unverifiedIngredients = useMemo(
        () => sortedIngredients.filter((item) => !item.verified),
        [sortedIngredients]
    );

    /** Ingredients added by the logged-in user. */
    const myIngredients = useMemo(
        () =>
            currentUserId
                ? sortedIngredients.filter((item) => item.userId === currentUserId)
                : [],
        [sortedIngredients, currentUserId]
    );

    /** Hidden ingredients that match the search text. They are loaded once and filtered in the browser. */
    const matchingHiddenIngredients = useMemo(
        () =>
            sortIngredients(
                hiddenIngredients.filter((item) => matchesIngredientQuery(item, search)),
                isEn,
                isSearching
            ),
        [hiddenIngredients, search, isEn, isSearching]
    );

    /** Checks if the user may hide an ingredient: administrators any, users only their own unverified ones. */
    const canHide = (ingredient: Ingredient) =>
        isAdmin ||
        (!ingredient.verified && currentUserId !== null && ingredient.userId === currentUserId);

    /** Views available to the current user. */
    const views = isAdmin ? ADMIN_VIEWS : USER_VIEWS;
    /** Current view, or all ingredients when the chosen one is not available. */
    const activeView: ListView = views.includes(view) ? view : 'all';
    /** Ingredients shown in the current view. */
    const displayedIngredients =
        activeView === 'hidden'
            ? matchingHiddenIngredients
            : activeView === 'unverified'
                ? unverifiedIngredients
                : activeView === 'mine'
                    ? myIngredients
                    : sortedIngredients;

    /** Message shown when the current view is empty. */
    const emptyMessage =
        activeView === 'hidden'
            ? t('ingredients.emptyHidden')
            : activeView === 'unverified'
                ? t('ingredients.emptyUnverified')
                : activeView === 'mine'
                    ? t('ingredients.emptyMine')
                    : t('ingredients.empty');

    /** Updates the list after an ingredient is added or edited. */
    const handleSaved = (saved: Ingredient) => {
        const wasEdit = Boolean(editingIngredient);
        setShowCreateModal(false);
        setEditingIngredient(null);
        setError('');
        setSuccessMsg(wasEdit ? t('ingredients.updated') : t('ingredients.created'));

        setIngredients((prev) =>
            wasEdit
                ? prev.map((item) => (item.id === saved.id ? saved : item))
                : [...prev, saved]
        );
        if (selectedIngredient?.id === saved.id) {
            setSelectedIngredient(saved);
        }
    };

    /** Hides an ingredient from the users. */
    const handleHide = async (id: string) => {
        setError('');
        setSuccessMsg('');
        try {
            await axiosClient.delete(`/ingredients/${id}`);
            const hiddenItem = ingredients.find((item) => item.id === id);
            if (isAdmin && hiddenItem) {
                setHiddenIngredients((prev) => [...prev, hiddenItem]);
            }
            setHidingId(null);
            setSelectedIngredient((prev) => (prev?.id === id ? null : prev));
            setIngredients((prev) => prev.filter((item) => item.id !== id));
            setSuccessMsg(t('ingredients.hidden'));
        } catch (err) {
            setHidingId(null);
            if (axios.isAxiosError(err) && err.response?.status === 403) {
                setError(t('ingredients.hideForbidden'));
            } else {
                setError(t('ingredients.hideError'));
            }
        }
    };

    /** Restores a hidden ingredient, so it is visible again. */
    const handleRestore = async (id: string) => {
        setError('');
        setSuccessMsg('');
        try {
            const response = await axiosClient.patch<Ingredient>(`/ingredients/${id}/restore`);
            setHiddenIngredients((prev) => prev.filter((item) => item.id !== id));
            if (matchesIngredientQuery(response.data, search)) {
                setIngredients((prev) => [...prev, response.data]);
            }
            setSuccessMsg(t('ingredients.restored'));
        } catch {
            setError(t('ingredients.restoreError'));
        }
    };

    /** Marks an ingredient as verified, which blocks its editing by users. */
    const handleVerify = async (id: string) => {
        setError('');
        setSuccessMsg('');
        try {
            const response = await axiosClient.patch<Ingredient>(`/ingredients/${id}/verify`);
            setIngredients((prev) =>
                prev.map((item) => (item.id === id ? response.data : item))
            );
            setSuccessMsg(t('ingredients.verifiedSuccess'));
        } catch {
            setError(t('ingredients.verifyError'));
        }
    };

    /** Known weights of the selected ingredient, ready to be shown. */
    const selectedWeights: { label: string; value: string }[] = [];
    if (selectedIngredient) {
        if (selectedIngredient.packageWeightG != null) {
            selectedWeights.push({
                label: t('ingredients.packageWeight'),
                value: `${formatNumber(selectedIngredient.packageWeightG)} g`,
            });
        }
        if (selectedIngredient.servingWeightG != null) {
            selectedWeights.push({
                label: t('ingredients.servingWeight'),
                value: `${formatNumber(selectedIngredient.servingWeightG)} g`,
            });
        }
        if (selectedIngredient.pieceWeightG != null) {
            selectedWeights.push({
                label: t('ingredients.pieceWeight'),
                value: `${formatNumber(selectedIngredient.pieceWeightG)} g`,
            });
        }
    }

    /** Known vitamin values of the selected ingredient, ready to be shown. */
    const selectedVitamins: { label: string; value: string }[] = [];
    if (selectedIngredient) {
        if (selectedIngredient.vitaminA100g != null) {
            selectedVitamins.push({
                label: t('ingredients.vitaminA'),
                value: `${formatNumber(selectedIngredient.vitaminA100g)} µg`,
            });
        }
        if (selectedIngredient.vitaminC100g != null) {
            selectedVitamins.push({
                label: t('ingredients.vitaminC'),
                value: `${formatNumber(selectedIngredient.vitaminC100g)} mg`,
            });
        }
        if (selectedIngredient.vitaminD100g != null) {
            selectedVitamins.push({
                label: t('ingredients.vitaminD'),
                value: `${formatNumber(selectedIngredient.vitaminD100g)} µg`,
            });
        }
        if (selectedIngredient.vitaminE100g != null) {
            selectedVitamins.push({
                label: t('ingredients.vitaminE'),
                value: `${formatNumber(selectedIngredient.vitaminE100g)} mg`,
            });
        }
        if (selectedIngredient.vitaminB12100g != null) {
            selectedVitamins.push({
                label: t('ingredients.vitaminB12'),
                value: `${formatNumber(selectedIngredient.vitaminB12100g)} µg`,
            });
        }
    }

    return (
        <div className="max-w-3xl mx-auto mt-10 mb-10 p-6 bg-white rounded-lg shadow-md flex flex-col gap-6">
            <div className="flex items-center justify-between gap-4">
                <h2 className="text-2xl font-bold text-emerald-600">
                    {t('ingredients.title')}
                </h2>
                <button
                    type="button"
                    onClick={() => {
                        setError('');
                        setSuccessMsg('');
                        setShowCreateModal(true);
                    }}
                    className="bg-emerald-600 text-white font-bold px-4 py-2 rounded hover:bg-emerald-700 transition text-sm"
                >
                    + {t('ingredients.add')}
                </button>
            </div>

            {error && <p className="text-red-500 text-sm">{error}</p>}
            {successMsg && <p className="text-emerald-600 text-sm font-bold">{successMsg}</p>}

            <input
                type="text"
                placeholder={t('ingredients.searchPlaceholder')}
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                className="w-full border border-gray-300 p-2 rounded text-sm focus:outline-none focus:border-emerald-500"
            />

            <div className="flex flex-wrap gap-2 -mt-2">
                {views.map((v) => (
                    <button
                        key={v}
                        type="button"
                        onClick={() => {
                            setView(v);
                            setHidingId(null);
                        }}
                        className={`px-3 py-1.5 rounded text-xs font-semibold transition cursor-pointer ${
                            activeView === v
                                ? 'bg-emerald-600 text-white'
                                : 'bg-gray-100 text-gray-700 hover:bg-gray-200'
                        }`}
                    >
                        {t(`ingredients.view.${v}`)}
                    </button>
                ))}
            </div>

            <div className="flex flex-col divide-y divide-gray-200 border border-gray-200 rounded">
                {loading && activeView !== 'hidden' ? (
                    <p className="p-4 text-gray-500 text-sm text-center">{t('common.loading')}</p>
                ) : displayedIngredients.length === 0 ? (
                    <p className="p-4 text-gray-500 text-sm text-center">
                        {emptyMessage}
                    </p>
                ) : (
                    displayedIngredients.map((ingredient) => (
                        <div
                            key={ingredient.id}
                            onClick={() => setSelectedIngredient(ingredient)}
                            className="p-3.5 flex flex-col sm:flex-row sm:items-center justify-between gap-3 cursor-pointer hover:bg-gray-50 transition"
                        >
                            <div className="flex flex-col gap-1">
                                <div className="flex flex-wrap items-center gap-2">
                                    <span className="font-medium text-gray-800">
                                        {isEn && ingredient.nameEn ? ingredient.nameEn : ingredient.name}
                                    </span>
                                    {ingredient.brand && (
                                        <span className="text-xs text-gray-500">
                                            ({ingredient.brand})
                                        </span>
                                    )}
                                    {ingredient.verified && (
                                        <span className="inline-flex items-center gap-1 text-xs px-2 py-0.5 rounded-full bg-emerald-100 text-emerald-800 font-semibold">
                                            ✓ {t('ingredients.verifiedBadge')}
                                        </span>
                                    )}
                                </div>

                                <div className="text-xs text-gray-600">
                                    <span className="font-semibold text-emerald-700">
                                        {formatNumber(ingredient.calories100g)} kcal
                                    </span>{' '}
                                    / 100g · {t('macros.proteinShort')}:{' '}
                                    {formatNumber(ingredient.protein100g)}g ·{' '}
                                    {t('macros.fatShort')}: {formatNumber(ingredient.fats100g)}g ·{' '}
                                    {t('macros.carbsShort')}: {formatNumber(ingredient.carbs100g)}g
                                </div>
                            </div>

                            <div
                                onClick={(e) => e.stopPropagation()}
                                className="flex items-center gap-3 self-end sm:self-center shrink-0"
                            >
                                {activeView === 'hidden' ? (
                                    <button
                                        type="button"
                                        onClick={() => handleRestore(ingredient.id)}
                                        className="text-sm text-emerald-700 hover:underline font-medium"
                                    >
                                        {t('ingredients.restore')}
                                    </button>
                                ) : hidingId === ingredient.id ? (
                                    <>
                                        <span className="text-xs text-red-600 font-semibold">
                                            {t('ingredients.confirmHide')}
                                        </span>
                                        <button
                                            type="button"
                                            onClick={() => handleHide(ingredient.id)}
                                            className="bg-red-600 text-white text-sm px-3 py-1 rounded hover:bg-red-700 transition"
                                        >
                                            {t('ingredients.yes')}
                                        </button>
                                        <button
                                            type="button"
                                            onClick={() => setHidingId(null)}
                                            className="bg-gray-200 text-gray-700 text-sm px-3 py-1 rounded hover:bg-gray-300 transition"
                                        >
                                            {t('ingredients.no')}
                                        </button>
                                    </>
                                ) : (
                                    <>
                                        {isAdmin && !ingredient.verified && (
                                            <button
                                                type="button"
                                                onClick={() => handleVerify(ingredient.id)}
                                                className="text-sm text-emerald-700 hover:underline font-medium"
                                            >
                                                {t('ingredients.verify')}
                                            </button>
                                        )}

                                        {(!ingredient.verified || isAdmin) && (
                                            <button
                                                type="button"
                                                onClick={() => {
                                                    setHidingId(null);
                                                    setError('');
                                                    setSuccessMsg('');
                                                    setEditingIngredient(ingredient);
                                                }}
                                                className="text-sm text-emerald-700 hover:underline font-medium"
                                            >
                                                {t('ingredients.edit')}
                                            </button>
                                        )}

                                        {canHide(ingredient) && (
                                            <button
                                                type="button"
                                                onClick={() => setHidingId(ingredient.id)}
                                                className="text-sm text-red-600 hover:underline font-medium"
                                            >
                                                {t('ingredients.hide')}
                                            </button>
                                        )}
                                    </>
                                )}
                            </div>
                        </div>
                    ))
                )}
            </div>

            {selectedIngredient && (
                <div
                    onClick={() => setSelectedIngredient(null)}
                    className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4"
                >
                    <div
                        onClick={(e) => e.stopPropagation()}
                        className="bg-white rounded-xl shadow-xl w-full max-w-xl h-[540px] max-h-[85vh] flex flex-col overflow-hidden"
                    >
                        <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between gap-3 shrink-0">
                            <div className="flex flex-wrap items-center gap-2">
                                <h3 className="text-xl font-bold text-gray-800">
                                    {isEn && selectedIngredient.nameEn
                                        ? selectedIngredient.nameEn
                                        : selectedIngredient.name}
                                </h3>
                                {selectedIngredient.verified && (
                                    <span className="inline-flex items-center gap-1 text-xs px-2.5 py-0.5 rounded-full bg-emerald-100 text-emerald-800 font-semibold">
                                        ✓ {t('ingredients.verifiedBadge')}
                                    </span>
                                )}
                            </div>
                            <button
                                type="button"
                                onClick={() => setSelectedIngredient(null)}
                                aria-label={t('common.cancel')}
                                className="text-gray-400 hover:text-gray-700 text-2xl leading-none px-2 cursor-pointer"
                            >
                                ×
                            </button>
                        </div>

                        <div className="px-6 py-5 flex-1 overflow-y-auto flex flex-col gap-5 text-sm">
                            <div>
                                <div className="text-xs font-bold text-gray-500 uppercase tracking-wide mb-3">
                                    {t('ingredients.nutritionPer100g')}
                                </div>
                                <div className="grid grid-cols-4 gap-3 text-center">
                                    <div className="bg-emerald-50 rounded-lg p-3">
                                        <div className="text-xs text-gray-500 mb-0.5">
                                            {t('ingredients.calories')}
                                        </div>
                                        <div className="text-base font-bold text-emerald-700">
                                            {formatNumber(selectedIngredient.calories100g)} kcal
                                        </div>
                                    </div>
                                    <div className="bg-gray-50 rounded-lg p-3">
                                        <div className="text-xs text-gray-500 mb-0.5">
                                            {t('ingredients.protein')}
                                        </div>
                                        <div className="text-base font-semibold text-gray-800">
                                            {formatNumber(selectedIngredient.protein100g)}g
                                        </div>
                                    </div>
                                    <div className="bg-gray-50 rounded-lg p-3">
                                        <div className="text-xs text-gray-500 mb-0.5">
                                            {t('ingredients.fats')}
                                        </div>
                                        <div className="text-base font-semibold text-gray-800">
                                            {formatNumber(selectedIngredient.fats100g)}g
                                        </div>
                                    </div>
                                    <div className="bg-gray-50 rounded-lg p-3">
                                        <div className="text-xs text-gray-500 mb-0.5">
                                            {t('ingredients.carbs')}
                                        </div>
                                        <div className="text-base font-semibold text-gray-800">
                                            {formatNumber(selectedIngredient.carbs100g)}g
                                        </div>
                                    </div>
                                </div>
                            </div>

                            {selectedIngredient.brand ||
                            selectedIngredient.barcode ||
                            selectedWeights.length > 0 ||
                            selectedVitamins.length > 0 ? (
                                <div className="border-t border-gray-100 pt-4 flex flex-col gap-4">
                                    {selectedIngredient.brand && (
                                        <div className="flex items-center justify-between text-sm">
                                            <span className="font-semibold text-gray-600">
                                                {t('ingredients.brandLabel')}
                                            </span>
                                            <span className="text-gray-800">
                                                {selectedIngredient.brand}
                                            </span>
                                        </div>
                                    )}

                                    {selectedIngredient.barcode && (
                                        <div className="flex items-center justify-between text-sm">
                                            <span className="font-semibold text-gray-600">
                                                {t('ingredients.barcodeLabel')}
                                            </span>
                                            <span className="font-mono text-gray-800">
                                                {selectedIngredient.barcode}
                                            </span>
                                        </div>
                                    )}

                                    {selectedWeights.length > 0 && (
                                        <div>
                                            <div className="text-xs font-bold text-gray-500 uppercase tracking-wide mb-2">
                                                {t('ingredients.weightsSection')}
                                            </div>
                                            <div className="flex flex-col divide-y divide-gray-100 border border-gray-200 rounded-lg">
                                                {selectedWeights.map((w) => (
                                                    <div
                                                        key={w.label}
                                                        className="px-3.5 py-2.5 flex items-center justify-between text-sm"
                                                    >
                                                        <span className="text-gray-600">
                                                            {w.label}
                                                        </span>
                                                        <span className="font-medium text-gray-800">
                                                            {w.value}
                                                        </span>
                                                    </div>
                                                ))}
                                            </div>
                                        </div>
                                    )}

                                    {selectedVitamins.length > 0 && (
                                        <div>
                                            <div className="text-xs font-bold text-gray-500 uppercase tracking-wide mb-2">
                                                {t('ingredients.vitaminsShort')}
                                            </div>
                                            <div className="flex flex-col divide-y divide-gray-100 border border-gray-200 rounded-lg">
                                                {selectedVitamins.map((vit) => (
                                                    <div
                                                        key={vit.label}
                                                        className="px-3.5 py-2.5 flex items-center justify-between text-sm"
                                                    >
                                                        <span className="text-gray-600">
                                                            {vit.label}
                                                        </span>
                                                        <span className="font-medium text-gray-800">
                                                            {vit.value}
                                                        </span>
                                                    </div>
                                                ))}
                                            </div>
                                        </div>
                                    )}
                                </div>
                            ) : (
                                <p className="border-t border-gray-100 pt-4 text-sm italic text-gray-400">
                                    {t('ingredients.noDetails')}
                                </p>
                            )}
                        </div>
                    </div>
                </div>
            )}

            {showCreateModal && (
                <IngredientFormModal
                    onClose={() => setShowCreateModal(false)}
                    onSaved={handleSaved}
                />
            )}

            {editingIngredient && (
                <IngredientFormModal
                    ingredient={editingIngredient}
                    onClose={() => setEditingIngredient(null)}
                    onSaved={handleSaved}
                />
            )}
        </div>
    );
}