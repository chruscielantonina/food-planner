import { useState, useEffect, useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import { getBackendErrorMessage } from '../api/errors';
import type { Ingredient } from '../types/ingredient';
import {
    isCustomShoppingItem,
    isShoppingItemBought,
    type ShoppingListItemRequest,
    type ShoppingListItemResponse,
    type ShoppingListItemUpdateRequest,
} from '../types/shoppingList';
import { matchesIngredientQuery } from '../utils/ingredientSearch';

/** Properties of the shopping list item form. */
interface ShoppingListItemModalProps {
    /** Id of the shopping list. */
    listId: string;
    /** Item to edit; not given when a new one is added. */
    item?: ShoppingListItemResponse | null;
    /** Items already on the list, used to find duplicates. */
    existingItems: ShoppingListItemResponse[];
    /** Closes the form without saving. */
    onClose: () => void;
    /**
     * Called after saving. `wasEdit` is true for an edited item, and `merged` when the new product was added to
     * an item already on the list.
     */
    onSaved: (wasEdit: boolean, merged: boolean) => void;
}

/** Type of the item: an ingredient from the database or one with a custom name. */
type SourceMode = 'ingredient' | 'custom';

/** Units offered as quick buttons, the same as in the pantry, so moved products match its entries. */
const QUICK_UNITS = ['g', 'kg', 'ml', 'l', 'szt.', 'opak.'];

/**
 * Window with the form for adding or editing an item on a shopping list. A new item is chosen from the
 * ingredients or added under a custom name. When the same product is already on the list, the user is informed
 * that the amounts will be summed.
 */
export default function ShoppingListItemModal({
                                                  listId,
                                                  item,
                                                  existingItems,
                                                  onClose,
                                                  onSaved,
                                              }: ShoppingListItemModalProps) {
    const { t, i18n } = useTranslation();
    const isEn = i18n.language.startsWith('en');
    /** True when an existing item is being edited. */
    const isEdit = Boolean(item);
    /** True when the edited item has a custom name. */
    const isEditingCustom = item ? isCustomShoppingItem(item) : false;

    const [sourceMode, setSourceMode] = useState<SourceMode>('ingredient');
    const [ingredients, setIngredients] = useState<Ingredient[]>([]);
    const [loadingIngredients, setLoadingIngredients] = useState(!isEdit);
    const [ingredientSearch, setIngredientSearch] = useState('');
    const [selectedIngredientId, setSelectedIngredientId] = useState<string>('');

    const [customName, setCustomName] = useState(item && isEditingCustom ? item.name : '');
    const [amount, setAmount] = useState(item ? String(item.amount) : '100');
    const [unit, setUnit] = useState(item?.unit ?? 'g');

    const [submitting, setSubmitting] = useState(false);
    const [error, setError] = useState('');

    /** Loads the ingredients to choose from, only when a new item is added. */
    useEffect(() => {
        if (isEdit) return;

        const fetchIngredients = async () => {
            setLoadingIngredients(true);
            try {
                const response = await axiosClient.get<Ingredient[]>('/ingredients');
                setIngredients(response.data);
            } catch {
                setError(t('pantry.ingredientsLoadError'));
            } finally {
                setLoadingIngredients(false);
            }
        };

        fetchIngredients();
    }, [isEdit, t]);

    /** Ingredients that match the search text, verified ones first. */
    const filteredIngredients = useMemo(() => {
        const query = ingredientSearch.trim().toLowerCase();
        return [...ingredients]
            .filter((ing) => matchesIngredientQuery(ing, query))
            .sort((a, b) => {
                if (a.verified !== b.verified) {
                    return Number(b.verified) - Number(a.verified);
                }
                const nameA = isEn && a.nameEn ? a.nameEn : a.name;
                const nameB = isEn && b.nameEn ? b.nameEn : b.name;
                return nameA.localeCompare(nameB);
            });
    }, [ingredients, ingredientSearch, isEn]);

    /** Item not bought yet, with the same product and unit, which the new one will be merged into. */
    const duplicateItem = useMemo(() => {
        if (isEdit) return null;
        const trimmedUnit = unit.trim().toLowerCase();
        return (
            existingItems.find((existing) => {
                if (isShoppingItemBought(existing)) return false;
                if ((existing.unit ?? '').toLowerCase() !== trimmedUnit) return false;
                if (sourceMode === 'ingredient') {
                    return Boolean(selectedIngredientId) && existing.ingredientId === selectedIngredientId;
                }
                const trimmedName = customName.trim().toLowerCase();
                return (
                    trimmedName !== '' &&
                    isCustomShoppingItem(existing) &&
                    existing.name.toLowerCase() === trimmedName
                );
            }) ?? null
        );
    }, [isEdit, existingItems, sourceMode, selectedIngredientId, customName, unit]);

    /** Changes the type of the item and sets the default unit and amount. */
    const handleModeChange = (mode: SourceMode) => {
        setSourceMode(mode);
        setError('');
        if (mode === 'ingredient') {
            setUnit('g');
            setAmount('100');
        } else {
            setUnit('szt.');
            setAmount('1');
        }
    };

    /** Validates the form and saves the item. */
    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');

        const parsedAmount = parseFloat(amount);
        if (Number.isNaN(parsedAmount) || parsedAmount <= 0) {
            setError(t('pantry.invalidAmount'));
            return;
        }

        const trimmedUnit = unit.trim();
        if (!trimmedUnit) {
            setError(t('shoppingList.item.unitRequired'));
            return;
        }

        setSubmitting(true);
        try {
            if (isEdit && item) {
                const payload: ShoppingListItemUpdateRequest = {
                    amount: parsedAmount,
                    unit: trimmedUnit,
                };
                if (isEditingCustom) {
                    const trimmedCustomName = customName.trim();
                    if (!trimmedCustomName) {
                        setError(t('pantry.nameRequired'));
                        setSubmitting(false);
                        return;
                    }
                    payload.customName = trimmedCustomName;
                }

                await axiosClient.patch(`/shopping-lists/${listId}/items/${item.id}`, payload);
                onSaved(true, false);
            } else {
                const payload: ShoppingListItemRequest = {
                    amount: parsedAmount,
                    unit: trimmedUnit,
                };

                if (sourceMode === 'ingredient') {
                    if (!selectedIngredientId) {
                        setError(t('pantry.selectIngredientRequired'));
                        setSubmitting(false);
                        return;
                    }
                    payload.ingredientId = selectedIngredientId;
                } else {
                    const trimmedCustomName = customName.trim();
                    if (!trimmedCustomName) {
                        setError(t('pantry.nameRequired'));
                        setSubmitting(false);
                        return;
                    }
                    payload.customName = trimmedCustomName;
                }

                const response = await axiosClient.post<ShoppingListItemResponse>(
                    `/shopping-lists/${listId}/items`,
                    payload
                );
                const merged = existingItems.some((existing) => existing.id === response.data.id);
                onSaved(false, merged);
            }
        } catch (err) {
            setError(getBackendErrorMessage(err) ?? t('shoppingList.item.saveError'));
        } finally {
            setSubmitting(false);
        }
    };

    return (
        <div
            onClick={onClose}
            className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4"
        >
            <div
                onClick={(e) => e.stopPropagation()}
                className="bg-white rounded-xl shadow-xl w-full max-w-xl max-h-[85vh] flex flex-col overflow-hidden"
            >
                <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between gap-3 shrink-0">
                    <h3 className="text-xl font-bold text-gray-800">
                        {isEdit ? t('shoppingList.item.editTitle') : t('shoppingList.item.addTitle')}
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

                <form
                    onSubmit={handleSubmit}
                    className="px-6 py-5 flex-1 overflow-y-auto flex flex-col gap-4"
                >
                    {error && <p className="text-red-500 text-sm">{error}</p>}

                    {isEdit && item ? (
                        isEditingCustom ? (
                            <div>
                                <label className="block text-xs font-bold text-gray-600 uppercase tracking-wide mb-1.5">
                                    {t('pantry.customNameLabel')}
                                </label>
                                <input
                                    type="text"
                                    value={customName}
                                    onChange={(e) => setCustomName(e.target.value)}
                                    className="w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                    required
                                />
                            </div>
                        ) : (
                            <div className="p-3 bg-gray-50 border border-gray-200 rounded-lg">
                                <div className="text-xs text-gray-500">{t('pantry.productLabel')}</div>
                                <div className="font-semibold text-gray-800">
                                    {isEn && item.nameEn ? item.nameEn : item.name}
                                </div>
                                <div className="text-xs text-gray-400 mt-0.5">
                                    {t('shoppingList.item.catalogNameLocked')}
                                </div>
                            </div>
                        )
                    ) : (
                        <>
                            <div className="grid grid-cols-2 gap-2 bg-gray-100 p-1 rounded-lg">
                                <button
                                    type="button"
                                    onClick={() => handleModeChange('ingredient')}
                                    className={`py-2 rounded-md text-sm font-semibold transition cursor-pointer ${
                                        sourceMode === 'ingredient'
                                            ? 'bg-white text-emerald-700 shadow-sm'
                                            : 'text-gray-600 hover:text-gray-800'
                                    }`}
                                >
                                    {t('pantry.fromCatalog')}
                                </button>
                                <button
                                    type="button"
                                    onClick={() => handleModeChange('custom')}
                                    className={`py-2 rounded-md text-sm font-semibold transition cursor-pointer ${
                                        sourceMode === 'custom'
                                            ? 'bg-white text-emerald-700 shadow-sm'
                                            : 'text-gray-600 hover:text-gray-800'
                                    }`}
                                >
                                    {t('shoppingList.item.customProduct')}
                                </button>
                            </div>

                            {sourceMode === 'ingredient' ? (
                                <div className="flex flex-col gap-2">
                                    <label className="block text-xs font-bold text-gray-600 uppercase tracking-wide">
                                        {t('pantry.selectIngredient')}
                                    </label>
                                    <input
                                        type="text"
                                        placeholder={t('ingredients.searchPlaceholder')}
                                        value={ingredientSearch}
                                        onChange={(e) => setIngredientSearch(e.target.value)}
                                        className="w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                    />

                                    <div className="max-h-44 overflow-y-auto border border-gray-200 rounded-lg divide-y divide-gray-100">
                                        {loadingIngredients ? (
                                            <p className="p-3 text-xs text-gray-500 text-center">
                                                {t('common.loading')}
                                            </p>
                                        ) : filteredIngredients.length === 0 ? (
                                            <p className="p-3 text-xs text-gray-400 text-center">
                                                {t('ingredients.empty')}
                                            </p>
                                        ) : (
                                            filteredIngredients.map((ing) => {
                                                const isSelected = selectedIngredientId === ing.id;
                                                const displayName =
                                                    isEn && ing.nameEn ? ing.nameEn : ing.name;
                                                return (
                                                    <button
                                                        key={ing.id}
                                                        type="button"
                                                        onClick={() => setSelectedIngredientId(ing.id)}
                                                        className={`w-full text-left px-3 py-2 text-sm flex items-center justify-between gap-2 transition cursor-pointer ${
                                                            isSelected
                                                                ? 'bg-emerald-50 text-emerald-800 font-semibold'
                                                                : 'hover:bg-gray-50 text-gray-700'
                                                        }`}
                                                    >
                                                        <span className="truncate">
                                                            {displayName}
                                                            {ing.brand && (
                                                                <span className="text-xs text-gray-400 font-normal ml-1">
                                                                    ({ing.brand})
                                                                </span>
                                                            )}
                                                        </span>
                                                        {ing.verified && (
                                                            <span className="text-xs px-2 py-0.5 rounded-full bg-emerald-100 text-emerald-800 font-semibold shrink-0">
                                                                ✓
                                                            </span>
                                                        )}
                                                    </button>
                                                );
                                            })
                                        )}
                                    </div>
                                </div>
                            ) : (
                                <div>
                                    <label className="block text-xs font-bold text-gray-600 uppercase tracking-wide mb-1.5">
                                        {t('pantry.customNameLabel')}
                                    </label>
                                    <input
                                        type="text"
                                        placeholder={t('shoppingList.item.customNamePlaceholder')}
                                        value={customName}
                                        onChange={(e) => setCustomName(e.target.value)}
                                        className="w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                        required
                                    />
                                    <p className="text-xs text-gray-400 mt-1">
                                        {t('shoppingList.item.customHint')}
                                    </p>
                                </div>
                            )}
                        </>
                    )}

                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                        <div>
                            <label className="block text-xs font-bold text-gray-600 uppercase tracking-wide mb-1.5">
                                {t('pantry.amountLabel')}
                            </label>
                            <input
                                type="number"
                                step="any"
                                min="0.01"
                                value={amount}
                                onChange={(e) => setAmount(e.target.value)}
                                className="w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                required
                            />
                        </div>

                        <div>
                            <label className="block text-xs font-bold text-gray-600 uppercase tracking-wide mb-1.5">
                                {t('pantry.unitLabel')}
                            </label>
                            <input
                                type="text"
                                placeholder="g, ml, szt."
                                value={unit}
                                onChange={(e) => setUnit(e.target.value)}
                                className="w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                                required
                            />
                            <div className="flex flex-wrap gap-1.5 mt-1.5">
                                {QUICK_UNITS.map((u) => (
                                    <button
                                        key={u}
                                        type="button"
                                        onClick={() => setUnit(u)}
                                        className={`text-xs px-2 py-0.5 rounded border transition cursor-pointer ${
                                            unit === u
                                                ? 'bg-emerald-50 border-emerald-500 text-emerald-700 font-semibold'
                                                : 'bg-gray-50 border-gray-200 text-gray-600 hover:border-emerald-400'
                                        }`}
                                    >
                                        {u}
                                    </button>
                                ))}
                            </div>
                        </div>
                    </div>

                    {duplicateItem && (
                        <p className="text-xs text-sky-800 bg-sky-50 border border-sky-200 rounded-lg px-3 py-2">
                            {t('shoppingList.item.mergeHint', {
                                name: isEn && duplicateItem.nameEn ? duplicateItem.nameEn : duplicateItem.name,
                                amount: `${Math.round(duplicateItem.amount * 100) / 100} ${duplicateItem.unit}`,
                            })}
                        </p>
                    )}

                    <div className="flex justify-end gap-2 pt-3 border-t border-gray-100 mt-auto">
                        <button
                            type="button"
                            onClick={onClose}
                            className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-200 hover:bg-gray-300 transition cursor-pointer"
                        >
                            {t('common.cancel')}
                        </button>
                        <button
                            type="submit"
                            disabled={submitting}
                            className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition disabled:opacity-50 cursor-pointer"
                        >
                            {submitting ? t('common.loading') : t('common.save')}
                        </button>
                    </div>
                </form>
            </div>
        </div>
    );
}
