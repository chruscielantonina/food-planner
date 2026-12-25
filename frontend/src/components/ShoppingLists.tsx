import { useState, useEffect, useMemo, useCallback } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import { localizedName } from '../utils/localizedName';
import { getBackendErrorMessage } from '../api/errors';
import type { PantryResponse } from '../types/pantry';
import type { Ingredient } from '../types/ingredient';
import {
    buildDefaultListName,
    getFreePantryAmount,
    isCustomShoppingItem,
    isShoppingItemBought,
    type ShoppingListItemResponse,
    type ShoppingListResponse,
} from '../types/shoppingList';
import ShoppingListFormModal, { type ShoppingListFormMode } from './ShoppingListFormModal';
import ShoppingListItemModal from './ShoppingListItemModal';
import TransferToPantryModal from './TransferToPantryModal';

/**
 * Formats the amount of an item: whole grams from 10 g up, one decimal place otherwise.
 *
 * @param value - the amount to format
 * @param unit - the unit of the amount
 * @returns the rounded amount as text
 */
function formatItemAmount(value: number, unit: string): string {
    if (unit === 'g' && Math.abs(value) >= 10) return String(Math.round(value));
    return String(Math.round(value * 10) / 10);
}

/**
 * Calculates how many pieces to buy for an amount in grams. The result is rounded up, because shops sell whole
 * pieces, but small excesses such as 2.1 pieces are ignored. Counts above 20, e.g. of single berries, are not
 * useful and are skipped.
 *
 * @param amountG - the amount in grams
 * @param pieceWeightG - the weight of one piece in grams, if known
 * @returns the number of pieces, or null when it is unknown or not useful
 */
function piecesFor(amountG: number, pieceWeightG: number | null | undefined): number | null {
    if (!pieceWeightG || pieceWeightG <= 0 || amountG <= 0) return null;
    const pieces = Math.max(1, Math.ceil(amountG / pieceWeightG - 0.15));
    return pieces <= 20 ? pieces : null;
}

/**
 * Formats a date for the given locale.
 *
 * @param dateStr - the date, optionally with a time, in the ISO format
 * @param locale - the locale used to format the date
 * @returns the formatted date, or the original text when it is not a valid date
 */
function formatDate(dateStr: string, locale: string): string {
    const [year, month, day] = dateStr.slice(0, 10).split('-').map(Number);
    if (!year || !month || !day) return dateStr;
    return new Intl.DateTimeFormat(locale, {
        day: '2-digit',
        month: '2-digit',
        year: 'numeric',
    }).format(new Date(year, month - 1, day));
}

/**
 * Formats the date range of a list.
 *
 * @param list - the shopping list
 * @param locale - the locale used to format the dates
 * @returns the range, one date for a single day, or empty text when the list has no dates
 */
function formatRange(list: ShoppingListResponse, locale: string): string {
    if (!list.dateFrom) return '';
    if (!list.dateTo || list.dateFrom === list.dateTo) return formatDate(list.dateFrom, locale);
    return `${formatDate(list.dateFrom, locale)} – ${formatDate(list.dateTo, locale)}`;
}

/**
 * Calculates the progress of shopping.
 *
 * @param bought - the number of bought items
 * @param total - the number of all items
 * @returns the percentage of bought items
 */
function progressPercent(bought: number, total: number): number {
    if (total <= 0) return 0;
    return Math.round((bought / total) * 100);
}

/**
 * Page with the shopping lists of the user. Lists can be generated from the meal plan or created by hand,
 * renamed and deleted, and their items can be added, edited and marked as bought. Amounts can be reduced by the
 * stock from the pantry, and bought products can be moved to it.
 */
export default function ShoppingLists() {
    const { t, i18n } = useTranslation();
    const locale = i18n.language.startsWith('pl') ? 'pl-PL' : 'en-US';
    const isEn = i18n.language.startsWith('en');
    const [searchParams, setSearchParams] = useSearchParams();

    const [lists, setLists] = useState<ShoppingListResponse[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [successMsg, setSuccessMsg] = useState('');

    /** Type of the list that is being created, or null when the form is closed. */
    const [formMode, setFormMode] = useState<ShoppingListFormMode | null>(null);
    const [showAddItem, setShowAddItem] = useState(false);
    /** Item opened in the edit form. */
    const [editingItem, setEditingItem] = useState<ShoppingListItemResponse | null>(null);
    const [showTransfer, setShowTransfer] = useState(false);

    const [isRenaming, setIsRenaming] = useState(false);
    /** New name of the list, not saved yet. */
    const [nameDraft, setNameDraft] = useState('');
    const [confirmDeleteList, setConfirmDeleteList] = useState(false);
    /** Id of the item whose deletion waits for confirmation. */
    const [deletingItemId, setDeletingItemId] = useState<string | null>(null);
    const [busy, setBusy] = useState(false);

    const [showPantry, setShowPantry] = useState(false);
    const [pantry, setPantry] = useState<PantryResponse | null>(null);
    const [pantryLoading, setPantryLoading] = useState(false);
    /** Weights of one piece by ingredient id, used to show grams also as pieces. */
    const [pieceWeights, setPieceWeights] = useState<Map<string, number>>(new Map());

    /** Loads all lists once; later changes update the page or reload a single list. */
    useEffect(() => {
        let cancelled = false;
        axiosClient
            .get<ShoppingListResponse[]>('/shopping-lists')
            .then((response) => {
                if (!cancelled) setLists(response.data);
            })
            .catch(() => {
                if (!cancelled) setError(t('shoppingList.loadError'));
            })
            .finally(() => {
                if (!cancelled) setLoading(false);
            });
        return () => {
            cancelled = true;
        };
    }, [t]);

    /** Loads the piece weights of the ingredients. */
    useEffect(() => {
        let cancelled = false;
        axiosClient
            .get<Ingredient[]>('/ingredients')
            .then((response) => {
                if (cancelled) return;
                const weights = new Map<string, number>();
                response.data.forEach((ing) => {
                    if (ing.pieceWeightG && ing.pieceWeightG > 0) weights.set(ing.id, ing.pieceWeightG);
                });
                setPieceWeights(weights);
            })
            .catch(() => {
                /** Without piece weights the list still works, it only shows grams. */
            });
        return () => {
            cancelled = true;
        };
    }, []);

    /** Loads the pantry for the preview. */
    const fetchPantry = useCallback(async () => {
        setPantryLoading(true);
        try {
            const response = await axiosClient.get<PantryResponse>('/pantry');
            setPantry(response.data);
        } catch {
            setPantry(null);
        } finally {
            setPantryLoading(false);
        }
    }, []);

    /** Id of the selected list from the page address. */
    const selectedParam = searchParams.get('list');
    /** List that is shown: the selected one or the first one. */
    const selectedList = useMemo(
        () => lists.find((l) => l.id === selectedParam) ?? lists[0] ?? null,
        [lists, selectedParam]
    );

    /** Clears the error and success messages. */
    const resetMessages = () => {
        setError('');
        setSuccessMsg('');
    };

    /** Shows another list and stores its id in the page address. */
    const selectList = (listId: string) => {
        resetMessages();
        setIsRenaming(false);
        setConfirmDeleteList(false);
        setDeletingItemId(null);
        setSearchParams({ list: listId }, { replace: true });
    };

    /** Loads one list again and refreshes the pantry preview when it is open. */
    const reloadList = useCallback(
        async (listId: string) => {
            try {
                const response = await axiosClient.get<ShoppingListResponse>(`/shopping-lists/${listId}`);
                setLists((prev) => prev.map((l) => (l.id === listId ? response.data : l)));
            } catch {
                setError(t('shoppingList.loadError'));
            }
            if (showPantry) {
                fetchPantry();
            }
        },
        [t, showPantry, fetchPantry]
    );

    /** All items of the shown list. */
    const items = useMemo(() => selectedList?.items ?? [], [selectedList]);
    /** Items that are not bought yet. */
    const toBuyItems = useMemo(() => items.filter((i) => !isShoppingItemBought(i)), [items]);
    /** Items marked as bought. */
    const boughtItems = useMemo(() => items.filter((i) => isShoppingItemBought(i)), [items]);
    /** Number of items to buy that are at least partly in the pantry. */
    const coveredByPantryCount = useMemo(
        () => toBuyItems.filter((i) => getFreePantryAmount(i) > 0).length,
        [toBuyItems]
    );

    /** Adds the created list to the page and shows it. */
    const handleCreated = (list: ShoppingListResponse, mode: ShoppingListFormMode) => {
        setFormMode(null);
        setLists((prev) => [list, ...prev.filter((l) => l.id !== list.id)]);
        setSearchParams({ list: list.id }, { replace: true });
        setIsRenaming(false);
        setConfirmDeleteList(false);
        setError('');
        if (mode === 'generate') {
            setSuccessMsg(
                list.items.length > 0
                    ? t('shoppingList.generated', { count: list.items.length })
                    : t('shoppingList.generatedEmpty')
            );
        } else {
            setSuccessMsg(t('shoppingList.created'));
        }
    };

    /** Opens the field for changing the name of the list. */
    const startRename = () => {
        if (!selectedList) return;
        resetMessages();
        setNameDraft(selectedList.name);
        setIsRenaming(true);
    };

    /** Saves the new name of the list. */
    const saveRename = async (newName?: string) => {
        if (!selectedList) return;
        const trimmed = (newName ?? nameDraft).trim();
        if (!trimmed) {
            setError(t('shoppingList.nameRequired'));
            return;
        }
        if (trimmed === selectedList.name) {
            setIsRenaming(false);
            return;
        }
        setBusy(true);
        resetMessages();
        try {
            const response = await axiosClient.patch<ShoppingListResponse>(
                `/shopping-lists/${selectedList.id}`,
                { name: trimmed }
            );
            setLists((prev) => prev.map((l) => (l.id === selectedList.id ? response.data : l)));
            setIsRenaming(false);
            setSuccessMsg(t('shoppingList.renamed'));
        } catch (err) {
            setError(getBackendErrorMessage(err) ?? t('shoppingList.saveError'));
        } finally {
            setBusy(false);
        }
    };

    /** Deletes the shown list and selects the next one. */
    const handleDeleteList = async () => {
        if (!selectedList) return;
        setBusy(true);
        resetMessages();
        try {
            await axiosClient.delete(`/shopping-lists/${selectedList.id}`);
            const remaining = lists.filter((l) => l.id !== selectedList.id);
            setLists(remaining);
            setConfirmDeleteList(false);
            if (remaining.length > 0) {
                setSearchParams({ list: remaining[0].id }, { replace: true });
            } else {
                setSearchParams({}, { replace: true });
            }
            setSuccessMsg(t('shoppingList.deleted'));
        } catch (err) {
            setError(getBackendErrorMessage(err) ?? t('shoppingList.deleteError'));
        } finally {
            setBusy(false);
        }
    };

    /** Marks an item as bought or not. The page changes at once, and the list is reloaded if saving fails. */
    const toggleBought = async (item: ShoppingListItemResponse) => {
        if (!selectedList) return;
        const listId = selectedList.id;
        const nextBought = !isShoppingItemBought(item);

        setLists((prev) =>
            prev.map((l) => {
                if (l.id !== listId) return l;
                const nextItems = l.items.map((i) =>
                    i.id === item.id ? { ...i, bought: nextBought, isBought: nextBought } : i
                );
                return {
                    ...l,
                    items: nextItems,
                    boughtItems: nextItems.filter((i) => isShoppingItemBought(i)).length,
                };
            })
        );

        try {
            await axiosClient.patch(`/shopping-lists/${listId}/items/${item.id}`, {
                isBought: nextBought,
            });
        } catch (err) {
            setError(getBackendErrorMessage(err) ?? t('shoppingList.saveError'));
            await reloadList(listId);
        }
    };

    /** Deletes an item from the list. */
    const handleDeleteItem = async (itemId: string) => {
        if (!selectedList) return;
        resetMessages();
        try {
            await axiosClient.delete(`/shopping-lists/${selectedList.id}/items/${itemId}`);
            setDeletingItemId(null);
            await reloadList(selectedList.id);
        } catch (err) {
            setDeletingItemId(null);
            setError(getBackendErrorMessage(err) ?? t('shoppingList.deleteError'));
        }
    };

    /** Reduces the amounts on the list by the stock from the pantry. */
    const handleDeductPantry = async () => {
        if (!selectedList) return;
        setBusy(true);
        resetMessages();
        try {
            const response = await axiosClient.post<ShoppingListResponse>(
                `/shopping-lists/${selectedList.id}/deduct-pantry`
            );
            setLists((prev) => prev.map((l) => (l.id === selectedList.id ? response.data : l)));
            setSuccessMsg(t('shoppingList.pantryDeducted'));
        } catch (err) {
            setError(getBackendErrorMessage(err) ?? t('shoppingList.saveError'));
        } finally {
            setBusy(false);
        }
    };

    /** Reloads the list after an item is added, merged or edited. */
    const handleItemSaved = async (wasEdit: boolean, merged: boolean) => {
        setShowAddItem(false);
        setEditingItem(null);
        setError('');
        setSuccessMsg(
            wasEdit
                ? t('shoppingList.item.updated')
                : merged
                    ? t('shoppingList.item.merged')
                    : t('shoppingList.item.added')
        );
        if (selectedList) {
            await reloadList(selectedList.id);
        }
    };

    /** Reloads the list after bought products are moved to the pantry. */
    const handleTransferred = async (count: number) => {
        setShowTransfer(false);
        setError('');
        setSuccessMsg(t('shoppingList.transfer.done', { count }));
        if (selectedList) {
            await reloadList(selectedList.id);
        }
        if (showPantry) {
            fetchPantry();
        }
    };

    /** Shows or hides the pantry preview. */
    const togglePantryPreview = () => {
        const next = !showPantry;
        setShowPantry(next);
        if (next) {
            fetchPantry();
        }
    };

    /** Renders an item with its amount, information about the pantry and action buttons. */
    const renderItemRow = (item: ShoppingListItemResponse) => {
        const bought = isShoppingItemBought(item);
        const freePantry = getFreePantryAmount(item);
        const deducted = item.pantryDeductedAmount ?? 0;
        const fullyCovered = !bought && freePantry >= item.amount;
        const partlyCovered = !bought && freePantry > 0 && !fullyCovered;
        const alreadyDeducted = !bought && freePantry === 0 && deducted > 0;
        const pieces =
            item.unit === 'g' && item.ingredientId
                ? piecesFor(item.amount, pieceWeights.get(item.ingredientId))
                : null;

        return (
            <div
                key={item.id}
                className={`p-3 flex flex-col sm:flex-row sm:items-center justify-between gap-3 ${
                    bought ? 'bg-gray-50' : fullyCovered ? 'bg-emerald-50/40' : ''
                }`}
            >
                <label className="flex items-start gap-3 min-w-0 cursor-pointer flex-1">
                    <input
                        type="checkbox"
                        checked={bought}
                        onChange={() => toggleBought(item)}
                        className="mt-1 w-4 h-4 accent-emerald-600 cursor-pointer shrink-0"
                        aria-label={t('shoppingList.markBought')}
                    />
                    <div className="flex flex-col gap-1 min-w-0">
                        <div className="flex flex-wrap items-center gap-2">
                            <span
                                className={`font-medium ${
                                    bought ? 'text-gray-400 line-through' : 'text-gray-800'
                                }`}
                            >
                                {localizedName(item.name, item.nameEn, isEn)}
                            </span>
                            <span
                                className={`text-xs px-2 py-0.5 rounded-full font-semibold ${
                                    bought ? 'bg-gray-100 text-gray-500' : 'bg-emerald-100 text-emerald-800'
                                }`}
                            >
                                {formatItemAmount(item.amount, item.unit)} {item.unit}
                                {pieces !== null && ` (≈ ${pieces} ${t('ingredients.unitPiece')})`}
                            </span>
                        </div>
                        {(fullyCovered || partlyCovered) && (
                            <span
                                className={`text-xs ${
                                    fullyCovered ? 'text-emerald-700 font-semibold' : 'text-amber-700'
                                }`}
                            >
                                {fullyCovered
                                    ? t('shoppingList.inPantryEnough', {
                                        amount: `${formatItemAmount(freePantry, item.unit)} ${item.unit}`,
                                    })
                                    : t('shoppingList.inPantryPartial', {
                                        amount: `${formatItemAmount(freePantry, item.unit)} ${item.unit}`,
                                    })}
                            </span>
                        )}
                        {alreadyDeducted && (
                            <span className="text-xs text-gray-500">
                                {t('shoppingList.pantryAlreadyDeducted', {
                                    amount: `${formatItemAmount(deducted, item.unit)} ${item.unit}`,
                                })}
                            </span>
                        )}
                    </div>
                </label>

                <div className="flex items-center gap-3 self-end sm:self-center shrink-0">
                    {deletingItemId === item.id ? (
                        <>
                            <span className="text-xs text-red-600 font-semibold">
                                {t('shoppingList.confirmDeleteItem')}
                            </span>
                            <button
                                type="button"
                                onClick={() => handleDeleteItem(item.id)}
                                className="bg-red-600 text-white text-sm px-3 py-1 rounded hover:bg-red-700 transition cursor-pointer"
                            >
                                {t('tags.yes')}
                            </button>
                            <button
                                type="button"
                                onClick={() => setDeletingItemId(null)}
                                className="bg-gray-200 text-gray-700 text-sm px-3 py-1 rounded hover:bg-gray-300 transition cursor-pointer"
                            >
                                {t('tags.no')}
                            </button>
                        </>
                    ) : (
                        <>
                            {fullyCovered && (
                                <button
                                    type="button"
                                    onClick={() => handleDeleteItem(item.id)}
                                    className="text-xs text-emerald-700 border border-emerald-300 bg-white px-2 py-1 rounded hover:bg-emerald-50 transition font-semibold cursor-pointer"
                                    title={t('shoppingList.haveAtHomeHint')}
                                >
                                    {t('shoppingList.haveAtHome')}
                                </button>
                            )}
                            <button
                                type="button"
                                onClick={() => {
                                    resetMessages();
                                    setDeletingItemId(null);
                                    setEditingItem(item);
                                }}
                                className="text-sm text-emerald-700 hover:underline font-medium cursor-pointer"
                            >
                                {t('pantry.edit')}
                            </button>
                            <button
                                type="button"
                                onClick={() => setDeletingItemId(item.id)}
                                className="text-sm text-red-600 hover:underline font-medium cursor-pointer"
                            >
                                {t('pantry.delete')}
                            </button>
                        </>
                    )}
                </div>
            </div>
        );
    };

    /** Renders the content of the pantry and marks the products that are on the list. */
    const renderPantryPreview = () => {
        if (!showPantry) return null;
        if (pantryLoading && !pantry) {
            return <p className="p-3 text-sm text-gray-500 text-center">{t('common.loading')}</p>;
        }
        const pantryItems = pantry?.items ?? [];
        if (pantryItems.length === 0) {
            return <p className="p-3 text-sm text-gray-500 text-center">{t('pantry.empty')}</p>;
        }
        const onListIngredientIds = new Set(items.map((i) => i.ingredientId).filter(Boolean));
        const onListCustomNames = new Set(
            items.filter((i) => isCustomShoppingItem(i)).map((i) => i.name.toLowerCase())
        );

        return (
            <div className="flex flex-col divide-y divide-gray-100 border border-gray-200 rounded max-h-72 overflow-y-auto">
                {pantryItems.map((p) => {
                    const days = p.daysUntilExpiration;
                    const expired = typeof days === 'number' && days < 0;
                    const soon = typeof days === 'number' && days >= 0 && days <= 3;
                    const onList =
                        (p.ingredientId && onListIngredientIds.has(p.ingredientId)) ||
                        (!p.ingredientId && onListCustomNames.has(p.name.toLowerCase()));
                    return (
                        <div
                            key={p.id}
                            className={`px-3 py-2 flex flex-wrap items-center justify-between gap-2 text-sm ${
                                onList ? 'bg-sky-50/60' : ''
                            }`}
                        >
                            <div className="flex flex-wrap items-center gap-2 min-w-0">
                                <span className={expired ? 'text-gray-400 line-through' : 'text-gray-800'}>
                                    {localizedName(p.name, p.nameEn, isEn)}
                                </span>
                                <span className="text-xs px-2 py-0.5 rounded-full bg-gray-100 text-gray-700 font-semibold">
                                    {formatItemAmount(p.amount, p.unit ?? '')}
                                    {p.unit ? ` ${p.unit}` : ''}
                                </span>
                                {onList && (
                                    <span className="text-xs px-2 py-0.5 rounded-full bg-sky-100 text-sky-800 font-semibold">
                                        {t('shoppingList.pantryPreview.onList')}
                                    </span>
                                )}
                            </div>
                            {p.expirationDate && (
                                <span
                                    className={`text-xs ${
                                        expired
                                            ? 'text-red-600 font-semibold'
                                            : soon
                                                ? 'text-amber-700 font-semibold'
                                                : 'text-gray-500'
                                    }`}
                                >
                                    {expired
                                        ? t('shoppingList.pantryPreview.expired')
                                        : `${t('pantry.bestBefore')}: ${formatDate(p.expirationDate, locale)}`}
                                </span>
                            )}
                        </div>
                    );
                })}
            </div>
        );
    };

    /** Renders the shown list: its name, progress, actions, items and the pantry preview. */
    const renderDetails = () => {
        if (!selectedList) return null;
        const total = selectedList.items.length;
        const bought = boughtItems.length;
        const percent = progressPercent(bought, total);
        const defaultName = buildDefaultListName(selectedList.dateFrom, selectedList.dateTo);

        return (
            <div className="bg-white rounded-lg shadow-md p-6 flex flex-col gap-5 min-w-0">
                <div className="flex flex-col gap-2">
                    {isRenaming ? (
                        <div className="flex flex-col gap-2">
                            <div className="flex flex-wrap items-center gap-2">
                                <input
                                    type="text"
                                    value={nameDraft}
                                    maxLength={100}
                                    autoFocus
                                    onChange={(e) => setNameDraft(e.target.value)}
                                    onKeyDown={(e) => {
                                        if (e.key === 'Enter') saveRename();
                                        if (e.key === 'Escape') setIsRenaming(false);
                                    }}
                                    className="flex-1 min-w-[12rem] border border-gray-300 p-2 rounded-lg text-lg font-bold text-gray-800 focus:outline-none focus:border-emerald-500"
                                />
                                <button
                                    type="button"
                                    disabled={busy}
                                    onClick={() => saveRename()}
                                    className="bg-emerald-600 text-white text-sm font-bold px-4 py-2 rounded hover:bg-emerald-700 transition disabled:opacity-50 cursor-pointer"
                                >
                                    {t('common.save')}
                                </button>
                                <button
                                    type="button"
                                    onClick={() => setIsRenaming(false)}
                                    className="bg-gray-200 text-gray-700 text-sm font-medium px-4 py-2 rounded hover:bg-gray-300 transition cursor-pointer"
                                >
                                    {t('common.cancel')}
                                </button>
                            </div>
                            {defaultName && nameDraft.trim() !== defaultName && (
                                <button
                                    type="button"
                                    onClick={() => setNameDraft(defaultName)}
                                    className="self-start text-xs text-emerald-700 hover:underline cursor-pointer"
                                >
                                    {t('shoppingList.restoreDefaultName', { name: defaultName })}
                                </button>
                            )}
                        </div>
                    ) : (
                        <div className="flex flex-wrap items-center gap-2">
                            <h3 className="text-xl font-bold text-gray-800 break-words">{selectedList.name}</h3>
                            <button
                                type="button"
                                onClick={startRename}
                                className="text-sm text-emerald-700 hover:underline font-medium cursor-pointer"
                                title={t('shoppingList.rename')}
                            >
                                ✎ {t('shoppingList.rename')}
                            </button>
                        </div>
                    )}
                    <div className="text-xs text-gray-500 flex flex-wrap gap-x-3 gap-y-1">
                        <span>
                            {t('shoppingList.range')}:{' '}
                            {formatRange(selectedList, locale) || t('shoppingList.noDates')}
                        </span>
                        {selectedList.createdAt && (
                            <span>
                                {t('shoppingList.createdAt')}: {formatDate(selectedList.createdAt, locale)}
                            </span>
                        )}
                    </div>

                    <div className="flex items-center gap-3">
                        <div className="flex-1 h-2 bg-gray-100 rounded-full overflow-hidden">
                            <div
                                className="h-full bg-emerald-500 transition-all"
                                style={{ width: `${percent}%` }}
                            />
                        </div>
                        <span className="text-xs text-gray-600 font-semibold shrink-0">
                            {t('shoppingList.progress', { bought, total })}
                        </span>
                    </div>
                </div>

                <div className="flex flex-wrap items-center gap-2">
                    <button
                        type="button"
                        onClick={() => {
                            resetMessages();
                            setShowAddItem(true);
                        }}
                        className="bg-emerald-600 text-white font-bold px-4 py-2 rounded hover:bg-emerald-700 transition text-sm cursor-pointer"
                    >
                        + {t('shoppingList.addItem')}
                    </button>
                    <button
                        type="button"
                        disabled={busy || coveredByPantryCount === 0}
                        onClick={handleDeductPantry}
                        title={t('shoppingList.deductPantryHint')}
                        className="bg-white text-emerald-700 border border-emerald-300 font-semibold px-3 py-2 rounded hover:bg-emerald-50 transition text-sm disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer"
                    >
                        {t('shoppingList.deductPantry')}
                        {coveredByPantryCount > 0 ? ` (${coveredByPantryCount})` : ''}
                    </button>
                    <button
                        type="button"
                        disabled={bought === 0}
                        onClick={() => {
                            resetMessages();
                            setShowTransfer(true);
                        }}
                        className="bg-white text-emerald-700 border border-emerald-300 font-semibold px-3 py-2 rounded hover:bg-emerald-50 transition text-sm disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer"
                    >
                        → {t('shoppingList.transferBought')}
                        {bought > 0 ? ` (${bought})` : ''}
                    </button>

                    <div className="ml-auto">
                        {confirmDeleteList ? (
                            <div className="flex items-center gap-2 bg-red-50 border border-red-200 px-3 py-1.5 rounded">
                                <span className="text-xs text-red-700 font-semibold">
                                    {t('shoppingList.confirmDeleteList', { count: total })}
                                </span>
                                <button
                                    type="button"
                                    disabled={busy}
                                    onClick={handleDeleteList}
                                    className="bg-red-600 text-white text-xs font-semibold px-2.5 py-1 rounded hover:bg-red-700 transition disabled:opacity-50 cursor-pointer"
                                >
                                    {t('tags.yes')}
                                </button>
                                <button
                                    type="button"
                                    onClick={() => setConfirmDeleteList(false)}
                                    className="bg-gray-200 text-gray-700 text-xs font-semibold px-2.5 py-1 rounded hover:bg-gray-300 transition cursor-pointer"
                                >
                                    {t('tags.no')}
                                </button>
                            </div>
                        ) : (
                            <button
                                type="button"
                                onClick={() => setConfirmDeleteList(true)}
                                className="text-sm text-red-600 hover:underline font-medium cursor-pointer"
                            >
                                {t('shoppingList.deleteList')}
                            </button>
                        )}
                    </div>
                </div>

                <div className="flex flex-col gap-2">
                    <h4 className="text-xs font-bold text-gray-600 uppercase tracking-wide">
                        {t('shoppingList.toBuy')} ({toBuyItems.length})
                    </h4>
                    <div className="flex flex-col divide-y divide-gray-200 border border-gray-200 rounded">
                        {toBuyItems.length === 0 ? (
                            <p className="p-4 text-gray-500 text-sm text-center">
                                {total === 0 ? t('shoppingList.emptyList') : t('shoppingList.allBought')}
                            </p>
                        ) : (
                            toBuyItems.map(renderItemRow)
                        )}
                    </div>
                </div>

                {boughtItems.length > 0 && (
                    <div className="flex flex-col gap-2">
                        <div className="flex flex-wrap items-center justify-between gap-2">
                            <h4 className="text-xs font-bold text-gray-600 uppercase tracking-wide">
                                {t('shoppingList.bought')} ({boughtItems.length})
                            </h4>
                            <span className="text-xs text-gray-400">{t('shoppingList.boughtHint')}</span>
                        </div>
                        <div className="flex flex-col divide-y divide-gray-200 border border-gray-200 rounded">
                            {boughtItems.map(renderItemRow)}
                        </div>
                    </div>
                )}

                <div className="flex flex-col gap-2 border-t border-gray-100 pt-4">
                    <button
                        type="button"
                        onClick={togglePantryPreview}
                        className="self-start text-sm font-semibold text-gray-700 hover:text-emerald-700 transition cursor-pointer"
                    >
                        {showPantry ? '▾' : '▸'} {t('shoppingList.pantryPreview.title')}
                        {pantry ? ` (${pantry.items.length})` : ''}
                    </button>
                    {showPantry && (
                        <p className="text-xs text-gray-400">{t('shoppingList.pantryPreview.hint')}</p>
                    )}
                    {renderPantryPreview()}
                </div>
            </div>
        );
    };

    return (
        <div className="max-w-6xl mx-auto mt-10 mb-10 flex flex-col gap-5">
            <div className="bg-white rounded-lg shadow-md p-6 flex flex-col gap-3">
                <div className="flex flex-wrap items-center justify-between gap-3">
                    <h2 className="text-2xl font-bold text-emerald-600">{t('shoppingList.title')}</h2>
                    <div className="flex flex-wrap items-center gap-2">
                        <button
                            type="button"
                            onClick={() => {
                                resetMessages();
                                setFormMode('manual');
                            }}
                            className="bg-white text-emerald-700 border border-emerald-300 font-semibold px-3 py-2 rounded hover:bg-emerald-50 transition text-sm cursor-pointer"
                        >
                            + {t('shoppingList.newEmpty')}
                        </button>
                        <button
                            type="button"
                            onClick={() => {
                                resetMessages();
                                setFormMode('generate');
                            }}
                            className="bg-emerald-600 text-white font-bold px-4 py-2 rounded hover:bg-emerald-700 transition text-sm cursor-pointer"
                        >
                            {t('shoppingList.generate')}
                        </button>
                    </div>
                </div>
                {error && <p className="text-red-500 text-sm">{error}</p>}
                {successMsg && <p className="text-emerald-600 text-sm font-bold">{successMsg}</p>}
            </div>

            {loading ? (
                <p className="text-gray-500 text-sm text-center">{t('common.loading')}</p>
            ) : lists.length === 0 ? (
                <div className="bg-white rounded-lg shadow-md p-10 flex flex-col items-center gap-3 text-center">
                    <p className="text-gray-700 font-semibold">{t('shoppingList.noLists')}</p>
                    <p className="text-sm text-gray-500 max-w-md">{t('shoppingList.noListsHint')}</p>
                </div>
            ) : (
                <div className="grid grid-cols-1 md:grid-cols-[18rem_1fr] gap-5 items-start">
                    <div className="bg-white rounded-lg shadow-md p-3 flex flex-col gap-2">
                        <h3 className="text-xs font-bold text-gray-600 uppercase tracking-wide px-1 pt-1">
                            {t('shoppingList.savedLists')} ({lists.length})
                        </h3>
                        {lists.map((list) => {
                            const isActive = selectedList?.id === list.id;
                            const total = list.items.length;
                            const bought = list.items.filter((i) => isShoppingItemBought(i)).length;
                            return (
                                <button
                                    key={list.id}
                                    type="button"
                                    onClick={() => selectList(list.id)}
                                    className={`text-left p-3 rounded-lg border transition cursor-pointer flex flex-col gap-1.5 ${
                                        isActive
                                            ? 'border-emerald-500 bg-emerald-50'
                                            : 'border-gray-200 hover:border-emerald-300 hover:bg-gray-50'
                                    }`}
                                >
                                    <span
                                        className={`font-semibold text-sm break-words ${
                                            isActive ? 'text-emerald-800' : 'text-gray-800'
                                        }`}
                                    >
                                        {list.name}
                                    </span>
                                    <span className="text-xs text-gray-500">
                                        {formatRange(list, locale) || t('shoppingList.noDates')}
                                    </span>
                                    <div className="flex items-center gap-2">
                                        <div className="flex-1 h-1.5 bg-gray-100 rounded-full overflow-hidden">
                                            <div
                                                className="h-full bg-emerald-500"
                                                style={{ width: `${progressPercent(bought, total)}%` }}
                                            />
                                        </div>
                                        <span className="text-xs text-gray-500 shrink-0">
                                            {bought}/{total}
                                        </span>
                                    </div>
                                </button>
                            );
                        })}
                    </div>

                    {renderDetails()}
                </div>
            )}

            {formMode && (
                <ShoppingListFormModal
                    mode={formMode}
                    onClose={() => setFormMode(null)}
                    onCreated={handleCreated}
                />
            )}

            {showAddItem && selectedList && (
                <ShoppingListItemModal
                    listId={selectedList.id}
                    existingItems={items}
                    onClose={() => setShowAddItem(false)}
                    onSaved={handleItemSaved}
                />
            )}

            {editingItem && selectedList && (
                <ShoppingListItemModal
                    listId={selectedList.id}
                    item={editingItem}
                    existingItems={items}
                    onClose={() => setEditingItem(null)}
                    onSaved={handleItemSaved}
                />
            )}

            {showTransfer && selectedList && (
                <TransferToPantryModal
                    listId={selectedList.id}
                    boughtItems={boughtItems}
                    onClose={() => setShowTransfer(false)}
                    onTransferred={handleTransferred}
                />
            )}
        </div>
    );
}
