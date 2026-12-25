import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import { localizedName } from '../utils/localizedName';
import { getBackendErrorMessage } from '../api/errors';
import type {
    ShoppingListItemResponse,
    TransferToPantryRequest,
    TransferToPantryResponse,
} from '../types/shoppingList';

/** Properties of the window for moving bought products to the pantry. */
interface TransferToPantryModalProps {
    /** Id of the shopping list. */
    listId: string;
    /** Items marked as bought. */
    boughtItems: ShoppingListItemResponse[];
    /** Closes the window without moving anything. */
    onClose: () => void;
    /** Called with the number of moved products. */
    onTransferred: (count: number) => void;
}

/**
 * Formats an amount without unnecessary decimal places.
 *
 * @param value - the amount to format
 * @returns the amount with at most two decimal places
 */
function formatAmount(value: number): string {
    return Number.isInteger(value) ? String(value) : String(Math.round(value * 100) / 100);
}

/**
 * Window for moving bought products from a shopping list to the pantry. The user can set one expiration date
 * for all products and a separate date for any of them. Both dates are optional.
 */
export default function TransferToPantryModal({
                                                  listId,
                                                  boughtItems,
                                                  onClose,
                                                  onTransferred,
                                              }: TransferToPantryModalProps) {
    const { t, i18n } = useTranslation();
    const isEn = i18n.language.startsWith('en');

    /** Expiration date used for products without their own date. */
    const [defaultExpiration, setDefaultExpiration] = useState('');
    /** Expiration dates of single products, by item id. An empty value means the default date. */
    const [itemExpirations, setItemExpirations] = useState<Record<string, string>>({});
    const [submitting, setSubmitting] = useState(false);
    const [error, setError] = useState('');

    /** Sets the expiration date of one product. */
    const setItemExpiration = (itemId: string, value: string) => {
        setItemExpirations((prev) => ({ ...prev, [itemId]: value }));
    };

    /** Moves the products to the pantry with the chosen dates. */
    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        setSubmitting(true);

        const payload: TransferToPantryRequest = {
            defaultExpirationDate: defaultExpiration || null,
            itemExpirations: Object.entries(itemExpirations)
                .filter(([, date]) => Boolean(date))
                .map(([itemId, expirationDate]) => ({ itemId, expirationDate })),
        };

        try {
            const response = await axiosClient.post<TransferToPantryResponse>(
                `/shopping-lists/${listId}/transfer-to-pantry`,
                payload
            );
            onTransferred(response.data?.transferredCount ?? boughtItems.length);
        } catch (err) {
            setError(getBackendErrorMessage(err) ?? t('shoppingList.transfer.error'));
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
                    <h3 className="text-xl font-bold text-gray-800">{t('shoppingList.transfer.title')}</h3>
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

                    <p className="text-sm text-gray-600">
                        {t('shoppingList.transfer.description', { count: boughtItems.length })}
                    </p>

                    <div>
                        <div className="flex items-center justify-between mb-1.5">
                            <label className="block text-xs font-bold text-gray-600 uppercase tracking-wide">
                                {t('shoppingList.transfer.defaultExpiration')}
                            </label>
                            {defaultExpiration && (
                                <button
                                    type="button"
                                    onClick={() => setDefaultExpiration('')}
                                    className="text-xs text-red-600 hover:underline cursor-pointer"
                                >
                                    {t('pantry.clearDate')}
                                </button>
                            )}
                        </div>
                        <input
                            type="date"
                            value={defaultExpiration}
                            onChange={(e) => setDefaultExpiration(e.target.value)}
                            className="w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500"
                        />
                        <p className="text-xs text-gray-400 mt-1">
                            {t('shoppingList.transfer.defaultExpirationHint')}
                        </p>
                    </div>

                    <div className="flex flex-col divide-y divide-gray-100 border border-gray-200 rounded-lg">
                        {boughtItems.map((item) => (
                            <div
                                key={item.id}
                                className="p-3 flex flex-col sm:flex-row sm:items-center justify-between gap-2"
                            >
                                <div className="flex flex-wrap items-center gap-2 min-w-0">
                                    <span className="font-medium text-gray-800 text-sm">
                                        {localizedName(item.name, item.nameEn, isEn)}
                                    </span>
                                    <span className="text-xs px-2 py-0.5 rounded-full bg-emerald-100 text-emerald-800 font-semibold">
                                        {formatAmount(item.amount)} {item.unit}
                                    </span>
                                </div>
                                <input
                                    type="date"
                                    value={itemExpirations[item.id] ?? ''}
                                    onChange={(e) => setItemExpiration(item.id, e.target.value)}
                                    title={t('shoppingList.transfer.itemExpiration')}
                                    className="border border-gray-300 p-1.5 rounded-lg text-xs focus:outline-none focus:border-emerald-500 shrink-0"
                                />
                            </div>
                        ))}
                    </div>
                    <p className="text-xs text-gray-400 -mt-2">{t('shoppingList.transfer.itemExpirationHint')}</p>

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
                            disabled={submitting || boughtItems.length === 0}
                            className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition disabled:opacity-50 cursor-pointer"
                        >
                            {submitting ? t('common.loading') : t('shoppingList.transfer.submit')}
                        </button>
                    </div>
                </form>
            </div>
        </div>
    );
}
