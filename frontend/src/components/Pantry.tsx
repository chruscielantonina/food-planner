import { useState, useEffect, useMemo, useCallback } from 'react';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import { localizedName } from '../utils/localizedName';
import {
    type PantryItemResponse,
    type PantryResponse,
} from '../types/pantry';
import PantryItemModal from './PantryItemModal';

/** Filter of the list by expiration status; `none` means products without a date. */
type StatusFilter = 'all' | 'expired' | 'expiring_soon' | 'fresh' | 'none';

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
 * Formats a `YYYY-MM-DD` date for the given locale.
 *
 * @param dateStr - the date as text
 * @param locale - the locale used to format the date
 * @returns the formatted date, or the original text when it is not a valid date
 */
function formatDate(dateStr: string, locale: string): string {
    const [year, month, day] = dateStr.split('-').map(Number);
    if (!year || !month || !day) return dateStr;
    return new Intl.DateTimeFormat(locale, {
        day: '2-digit',
        month: '2-digit',
        year: 'numeric',
    }).format(new Date(year, month - 1, day));
}

/**
 * Assigns a product to an expiration group, based on the status from the backend or on the number of days left.
 *
 * @param item - the product from the pantry
 * @returns the expiration group of the product
 */
function getExpirationCategory(item: PantryItemResponse): Exclude<StatusFilter, 'all'> {
    if (!item.expirationDate) return 'none';

    const status = (item.expirationStatus ?? '').toUpperCase();
    if (status === 'EXPIRED') return 'expired';
    if (status === 'EXPIRING_SOON' || status === 'WARNING') return 'expiring_soon';
    if (status === 'NO_EXPIRATION' || status === 'NONE') return 'none';

    if (typeof item.daysUntilExpiration === 'number') {
        if (item.daysUntilExpiration < 0) return 'expired';
        if (item.daysUntilExpiration <= 3) return 'expiring_soon';
    }

    return 'fresh';
}

/**
 * Page with the products the user has at home. It shows their amounts and expiration dates, counts those that
 * are expired or about to expire, and lets the user search and filter the list. Products can be added, edited
 * and deleted, and all expired ones can be removed at once.
 */
export default function Pantry() {
    const { t, i18n } = useTranslation();
    const locale = i18n.language.startsWith('pl') ? 'pl-PL' : 'en-US';
    const isEn = i18n.language.startsWith('en');

    const [pantry, setPantry] = useState<PantryResponse | null>(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [successMsg, setSuccessMsg] = useState('');

    const [search, setSearch] = useState('');
    const [statusFilter, setStatusFilter] = useState<StatusFilter>('all');

    const [showAddModal, setShowAddModal] = useState(false);
    /** Product opened in the edit form. */
    const [editingItem, setEditingItem] = useState<PantryItemResponse | null>(null);
    /** Id of the product whose deletion waits for confirmation. */
    const [deletingId, setDeletingId] = useState<string | null>(null);
    /** True when removing all expired products waits for confirmation. */
    const [confirmClearExpired, setConfirmClearExpired] = useState(false);

    /** Loads the content of the pantry. */
    const fetchPantry = useCallback(async () => {
        setLoading(true);
        setError('');
        try {
            const response = await axiosClient.get<PantryResponse>('/pantry');
            setPantry(response.data);
        } catch {
            setError(t('pantry.loadError'));
        } finally {
            setLoading(false);
        }
    }, [t]);

    /** Loads the pantry when the page opens. */
    useEffect(() => {
        const loadPantry = async () => {
            await fetchPantry();
        };
        loadPantry();
    }, [fetchPantry]);

    /** All products in the pantry. */
    const items = useMemo(() => pantry?.items ?? [], [pantry]);

    /** Products that match the search text and the status filter. */
    const visibleItems = useMemo(() => {
        const query = search.trim().toLowerCase();
        return items.filter((item) => {
            if (
                query &&
                !item.name.toLowerCase().includes(query) &&
                !(item.nameEn?.toLowerCase().includes(query) ?? false)
            ) {
                return false;
            }
            if (statusFilter !== 'all' && getExpirationCategory(item) !== statusFilter) {
                return false;
            }
            return true;
        });
    }, [items, search, statusFilter]);

    /** Reloads the pantry after a product is added or edited. */
    const handleSaved = async (wasEdit: boolean) => {
        setShowAddModal(false);
        setEditingItem(null);
        setError('');
        setSuccessMsg(wasEdit ? t('pantry.updated') : t('pantry.added'));
        await fetchPantry();
    };

    /** Deletes a product. */
    const handleDelete = async (itemId: string) => {
        setError('');
        setSuccessMsg('');
        try {
            await axiosClient.delete(`/pantry/items/${itemId}`);
            setDeletingId(null);
            setSuccessMsg(t('pantry.deleted'));
            await fetchPantry();
        } catch {
            setDeletingId(null);
            setError(t('pantry.deleteError'));
        }
    };

    /** Deletes all expired products. */
    const handleClearExpired = async () => {
        setError('');
        setSuccessMsg('');
        try {
            const response = await axiosClient.delete<{ deletedCount: number }>(
                '/pantry/items/expired'
            );
            setConfirmClearExpired(false);
            setSuccessMsg(
                t('pantry.expiredCleared', { count: response.data?.deletedCount ?? 0 })
            );
            await fetchPantry();
        } catch {
            setConfirmClearExpired(false);
            setError(t('pantry.deleteError'));
        }
    };

    /** Renders the expiration date of a product with a colored status label. */
    const renderExpirationInfo = (item: PantryItemResponse) => {
        const category = getExpirationCategory(item);
        if (category === 'none' || !item.expirationDate) {
            return (
                <span className="text-xs px-2 py-0.5 rounded-full bg-gray-100 text-gray-500">
                    {t('pantry.noExpiration')}
                </span>
            );
        }

        const formattedDate = formatDate(item.expirationDate, locale);
        const days = item.daysUntilExpiration;

        let relativeLabel = '';
        if (typeof days === 'number') {
            if (days < -1) {
                relativeLabel = t('pantry.expiredDaysAgo', { count: Math.abs(days) });
            } else if (days === -1) {
                relativeLabel = t('pantry.expiredYesterday');
            } else if (days === 0) {
                relativeLabel = t('pantry.expiresToday');
            } else if (days === 1) {
                relativeLabel = t('pantry.expiresTomorrow');
            } else {
                relativeLabel = t('pantry.expiresInDays', { count: days });
            }
        }

        const badgeClass =
            category === 'expired'
                ? 'bg-fat-500/15 text-fat-700 border border-fat-500/30 font-semibold'
                : category === 'expiring_soon'
                    ? 'bg-protein-500/15 text-protein-700 border border-protein-500/30 font-semibold'
                    : 'bg-emerald-50 text-emerald-700 border border-emerald-200';

        return (
            <div className="flex flex-wrap items-center gap-2 text-xs">
                <span className={`px-2 py-0.5 rounded-full ${badgeClass}`}>
                    {relativeLabel || t(`pantry.status.${category}`)}
                </span>
                <span className="text-gray-500">
                    {t('pantry.bestBefore')}: {formattedDate}
                </span>
            </div>
        );
    };

    const expiredCount = pantry?.expiredCount ?? 0;
    const expiringSoonCount = pantry?.expiringSoonCount ?? 0;
    const totalItems = pantry?.totalItems ?? items.length;

    return (
        <div className="max-w-3xl mx-auto mt-10 mb-10 p-6 bg-white rounded-lg shadow-md flex flex-col gap-5">
            <div className="flex flex-wrap items-center justify-between gap-3">
                <h2 className="text-2xl font-bold text-emerald-600">{t('pantry.title')}</h2>

                <div className="flex flex-wrap items-center gap-2">
                    {expiredCount > 0 &&
                        (confirmClearExpired ? (
                            <div className="flex items-center gap-2 bg-red-50 border border-red-200 px-3 py-1.5 rounded">
                                <span className="text-xs text-red-700 font-semibold">
                                    {t('pantry.confirmClearExpired', { count: expiredCount })}
                                </span>
                                <button
                                    type="button"
                                    onClick={handleClearExpired}
                                    className="bg-red-600 text-white text-xs font-semibold px-2.5 py-1 rounded hover:bg-red-700 transition cursor-pointer"
                                >
                                    {t('tags.yes')}
                                </button>
                                <button
                                    type="button"
                                    onClick={() => setConfirmClearExpired(false)}
                                    className="bg-gray-200 text-gray-700 text-xs font-semibold px-2.5 py-1 rounded hover:bg-gray-300 transition cursor-pointer"
                                >
                                    {t('tags.no')}
                                </button>
                            </div>
                        ) : (
                            <button
                                type="button"
                                onClick={() => setConfirmClearExpired(true)}
                                className="bg-red-50 text-red-700 border border-red-200 font-semibold px-3 py-2 rounded hover:bg-red-100 transition text-sm cursor-pointer"
                            >
                                {t('pantry.clearExpired')} ({expiredCount})
                            </button>
                        ))}

                    <button
                        type="button"
                        onClick={() => {
                            setError('');
                            setSuccessMsg('');
                            setShowAddModal(true);
                        }}
                        className="bg-emerald-600 text-white font-bold px-4 py-2 rounded hover:bg-emerald-700 transition text-sm cursor-pointer"
                    >
                        + {t('pantry.add')}
                    </button>
                </div>
            </div>

            <div
                role="note"
                className="bg-gray-50 border border-gray-200 text-gray-600 rounded-lg px-3 py-2 text-sm"
            >
                <p>
                    <span className="font-semibold">{t('pantry.verifyNoticeTitle')}</span>{' '}
                    {t('pantry.verifyNotice')}
                </p>
            </div>

            {error && <p className="text-red-500 text-sm">{error}</p>}
            {successMsg && <p className="text-emerald-600 text-sm font-bold">{successMsg}</p>}

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-2 sm:gap-3 sm:text-center">
                <div className="bg-gray-50 border border-gray-200 rounded-lg px-3 py-2 sm:p-3 flex items-center justify-between sm:block">
                    <div className="text-xs text-gray-500">{t('pantry.summaryTotal')}</div>
                    <div className="text-lg font-bold text-gray-800">{totalItems}</div>
                </div>
                <div className="bg-gray-50 border border-gray-200 rounded-lg px-3 py-2 sm:p-3 flex items-center justify-between sm:block">
                    <div className="text-xs text-gray-500">{t('pantry.summaryExpiringSoon')}</div>
                    <div className="text-lg font-bold text-protein-700">{expiringSoonCount}</div>
                </div>
                <div className="bg-gray-50 border border-gray-200 rounded-lg px-3 py-2 sm:p-3 flex items-center justify-between sm:block">
                    <div className="text-xs text-gray-500">{t('pantry.summaryExpired')}</div>
                    <div className="text-lg font-bold text-fat-700">{expiredCount}</div>
                </div>
            </div>

            <input
                type="text"
                placeholder={t('pantry.searchPlaceholder')}
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                className="w-full border border-gray-300 p-2 rounded text-sm focus:outline-none focus:border-emerald-500"
            />

            <div className="flex flex-wrap gap-2">
                {(['all', 'expired', 'expiring_soon', 'fresh', 'none'] as StatusFilter[]).map(
                    (filter) => (
                        <button
                            key={filter}
                            type="button"
                            onClick={() => setStatusFilter(filter)}
                            className={`px-3 py-1.5 rounded text-xs font-semibold transition cursor-pointer ${
                                statusFilter === filter
                                    ? 'bg-emerald-600 text-white'
                                    : 'bg-gray-100 text-gray-700 hover:bg-gray-200'
                            }`}
                        >
                            {t(`pantry.filters.${filter}`)}
                        </button>
                    )
                )}
            </div>

            <div className="flex flex-col divide-y divide-gray-200 border border-gray-200 rounded">
                {loading ? (
                    <p className="p-4 text-gray-500 text-sm text-center">{t('common.loading')}</p>
                ) : visibleItems.length === 0 ? (
                    <p className="p-4 text-gray-500 text-sm text-center">{t('pantry.empty')}</p>
                ) : (
                    visibleItems.map((item) => {
                        const category = getExpirationCategory(item);
                        const rowHighlight =
                            category === 'expired'
                                ? 'bg-fat-500/5'
                                : category === 'expiring_soon'
                                    ? 'bg-protein-500/5'
                                    : '';

                        return (
                            <div
                                key={item.id}
                                className={`p-3.5 flex flex-col sm:flex-row sm:items-center justify-between gap-3 ${rowHighlight}`}
                            >
                                <div className="flex flex-col gap-1.5 min-w-0">
                                    <div className="flex flex-wrap items-center gap-2">
                                        <span className="font-medium text-gray-800">
                                            {localizedName(item.name, item.nameEn, isEn)}
                                        </span>
                                        <span className="text-xs px-2 py-0.5 rounded-full bg-emerald-100 text-emerald-800 font-semibold">
                                            {formatAmount(item.amount)}
                                            {item.unit ? ` ${item.unit}` : ''}
                                        </span>
                                    </div>

                                    {renderExpirationInfo(item)}
                                </div>

                                <div className="flex items-center gap-3 self-end sm:self-center shrink-0">
                                    {deletingId === item.id ? (
                                        <>
                                            <span className="text-xs text-red-600 font-semibold">
                                                {t('pantry.confirmDelete')}
                                            </span>
                                            <button
                                                type="button"
                                                onClick={() => handleDelete(item.id)}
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
                                    ) : (
                                        <>
                                            <button
                                                type="button"
                                                onClick={() => {
                                                    setDeletingId(null);
                                                    setError('');
                                                    setSuccessMsg('');
                                                    setEditingItem(item);
                                                }}
                                                className="text-sm text-emerald-700 hover:underline font-medium cursor-pointer"
                                            >
                                                {t('pantry.edit')}
                                            </button>
                                            <button
                                                type="button"
                                                onClick={() => setDeletingId(item.id)}
                                                className="text-sm text-red-600 hover:underline font-medium cursor-pointer"
                                            >
                                                {t('pantry.delete')}
                                            </button>
                                        </>
                                    )}
                                </div>
                            </div>
                        );
                    })
                )}
            </div>

            {showAddModal && (
                <PantryItemModal
                    onClose={() => setShowAddModal(false)}
                    onSaved={handleSaved}
                />
            )}

            {editingItem && (
                <PantryItemModal
                    item={editingItem}
                    onClose={() => setEditingItem(null)}
                    onSaved={handleSaved}
                />
            )}
        </div>
    );
}