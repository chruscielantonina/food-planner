import { useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { localizedName } from '../utils/localizedName';
import type {
    PantryConsumeSkipped,
    PantryConsumptionGroup,
    PantryConsumptionItem,
    PantryConsumptionPreview,
} from '../types/pantry';

/** Properties of the window for deducting products from the pantry. */
interface PantryConsumeModalProps {
    /** Products that the meals will use, grouped by meal. */
    preview: PantryConsumptionPreview;
    /** True while the changes are being saved, which blocks the buttons. */
    busy?: boolean;
    /** Closes the window; the meal is neither moved nor added. */
    onCancel: () => void;
    /** Moves or adds the meal and leaves the pantry as it is. */
    onSkip: () => void;
    /** Moves or adds the meal and takes the checked products out of the pantry. */
    onConfirm: (skipped: PantryConsumeSkipped[]) => void;
}

/**
 * Creates a unique key of a product row.
 *
 * @param group - the meal the product belongs to
 * @param groupIndex - the position of the meal, used when it is not saved yet
 * @param item - the product
 * @returns the key of the row
 */
function rowKey(group: PantryConsumptionGroup, groupIndex: number, item: PantryConsumptionItem): string {
    return `${group.scheduledMealId ?? groupIndex}:${item.ingredientId}`;
}

/**
 * Formats a number for the given locale.
 *
 * @param value - the number to format
 * @param locale - the locale used to format the number
 * @returns the number with at most one decimal place
 */
function formatNumber(value: number, locale: string): string {
    return new Intl.NumberFormat(locale, { maximumFractionDigits: 1 }).format(value);
}

/**
 * Formats a `YYYY-MM-DD` date as a day and month.
 *
 * @param dateStr - the date as text
 * @param locale - the locale used to format the date
 * @param withYear - true to add the year
 * @returns the formatted date, or the original text when it is not a valid date
 */
function formatShortDate(dateStr: string, locale: string, withYear = false): string {
    const [year, month, day] = dateStr.split('-').map(Number);
    if (!year || !month || !day) return dateStr;
    return new Intl.DateTimeFormat(locale, {
        day: '2-digit',
        month: '2-digit',
        ...(withYear ? { year: 'numeric' } : {}),
    }).format(new Date(year, month - 1, day));
}

/**
 * Checks if a unit is grams or millilitres, which need no gram total next to them.
 *
 * @param unit - the unit to check
 * @returns true for `g` and `ml`
 */
function isMassUnit(unit: string): boolean {
    return ['g', 'ml'].includes(unit.trim().toLowerCase());
}

/**
 * Window shown when meals are moved or added to the diary. It lists the products from the pantry that the meals
 * use, and the user can uncheck those that should stay. Ingredients missing from the pantry are only listed.
 */
export default function PantryConsumeModal({
                                               preview,
                                               busy = false,
                                               onCancel,
                                               onSkip,
                                               onConfirm,
                                           }: PantryConsumeModalProps) {
    const { t, i18n } = useTranslation();
    const isEn = i18n.language.startsWith('en');
    const locale = isEn ? 'en-GB' : 'pl-PL';

    /** Meals that use at least one product from the pantry. */
    const groups = useMemo(
        () => preview.groups.filter((group) => group.items.length > 0),
        [preview]
    );
    /** Names of the ingredients that are not in the pantry, without repetitions. */
    const missingNames = useMemo(() => {
        const names = new Map<string, string>();
        for (const group of preview.groups) {
            for (const m of group.missing) {
                if (!names.has(m.ingredientId)) names.set(m.ingredientId, localizedName(m.name, m.nameEn, isEn));
            }
        }
        return [...names.values()];
    }, [preview, isEn]);

    /** Keys of the products that will not be deducted. */
    const [unchecked, setUnchecked] = useState<Set<string>>(new Set());
    /** Number of all listed products. */
    const totalRows = groups.reduce((sum, group) => sum + group.items.length, 0);
    /** Number of products that will be deducted. */
    const checkedCount = totalRows - unchecked.size;

    /** Checks or unchecks a product. */
    const toggleRow = (key: string) => {
        setUnchecked((prev) => {
            const next = new Set(prev);
            if (next.has(key)) next.delete(key);
            else next.add(key);
            return next;
        });
    };

    /** Confirms the deduction and passes the unchecked products to the parent. */
    const handleConfirm = () => {
        const skipped: PantryConsumeSkipped[] = [];
        groups.forEach((group, groupIndex) => {
            for (const item of group.items) {
                if (unchecked.has(rowKey(group, groupIndex, item))) {
                    skipped.push({ scheduledMealId: group.scheduledMealId, ingredientId: item.ingredientId });
                }
            }
        });
        onConfirm(skipped);
    };

    /** Describes the amount of a meal: the size of the batch, grams or portions. */
    const servingsLabel = (group: PantryConsumptionGroup) => {
        if (group.batchServings !== null) {
            return t('pantryConsume.batch', { count: group.batchServings });
        }
        if (group.unit === 'g') {
            return `${formatNumber(group.servings, locale)} g`;
        }
        return t('pantryConsume.servings', { count: group.servings });
    };

    /** The only meal in the window, or null when there are more. */
    const single = groups.length === 1 ? groups[0] : null;
    /** Date of the first meal that has one. */
    const firstDate = groups.find((g) => g.scheduledDate)?.scheduledDate ?? null;

    /** Text under the title: details of a single meal, or the date and the number of meals. */
    const subtitle = single
        ? [
            single.mealType
                ? [t(`mealTypes.${single.mealType}`), single.scheduledDate ? formatShortDate(single.scheduledDate, locale) : null]
                    .filter(Boolean)
                    .join(', ')
                : null,
            localizedName(single.name, single.nameEn, isEn),
            servingsLabel(single),
        ]
            .filter(Boolean)
            .join(' · ')
        : [firstDate ? formatShortDate(firstDate, locale, true) : null, t('pantryConsume.mealsCount', { count: groups.length })]
            .filter(Boolean)
            .join(' · ');

    /** Describes the stock of a product, with a total in grams when other units are used. */
    const stockText = (item: PantryConsumptionItem) => {
        const parts = item.stock.map((s) => `${formatNumber(s.amount, locale)} ${s.unit}`);
        const allMass = item.stock.every((s) => isMassUnit(s.unit));
        const text = parts.join(' + ');
        return allMass ? text : `${text} (${formatNumber(Math.round(item.stockGrams), locale)} g)`;
    };

    /** Returns the approximate number of deducted pieces, or null when it is unknown or not useful. */
    const piecesText = (item: PantryConsumptionItem) => {
        if (!item.pieceWeightG || item.pieceWeightG <= 0) return null;
        const pieces = Math.round((item.deductGrams / item.pieceWeightG) * 2) / 2;
        if (pieces <= 0 || pieces > 20) return null;
        return `≈ ${formatNumber(pieces, locale)} ${t('ingredients.unitPiece')}`;
    };

    return (
        <div
            onClick={busy ? undefined : onCancel}
            className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4"
        >
            <div
                onClick={(e) => e.stopPropagation()}
                className="bg-white rounded-xl shadow-xl w-full max-w-xl max-h-[85vh] flex flex-col overflow-hidden"
            >
                <div className="px-6 py-4 border-b border-gray-200 flex items-start justify-between gap-3 shrink-0">
                    <div className="min-w-0">
                        <h3 className="text-xl font-bold text-emerald-700">{t('pantryConsume.title')}</h3>
                        <p className="text-sm text-gray-500 mt-0.5">{subtitle}</p>
                    </div>
                    <button
                        type="button"
                        onClick={onCancel}
                        disabled={busy}
                        aria-label={t('common.cancel')}
                        className="text-gray-400 hover:text-gray-700 text-2xl leading-none px-2 cursor-pointer"
                    >
                        ×
                    </button>
                </div>

                <div className="px-6 py-4 flex-1 overflow-y-auto">
                    <div className="grid grid-cols-[1.5rem_1fr_7.5rem_4.5rem] sm:grid-cols-[1.5rem_1fr_10rem_5rem] gap-2 sm:gap-3 px-1 pb-1 text-xs text-gray-500">
                        <span />
                        <span>{t('pantryConsume.colIngredient')}</span>
                        <span>{t('pantryConsume.colStock')}</span>
                        <span className="text-right">{t('pantryConsume.colDeduct')}</span>
                    </div>

                    {groups.map((group, groupIndex) => (
                        <div key={group.scheduledMealId ?? groupIndex}>
                            {!single && (
                                <div className="flex items-baseline justify-between gap-3 mt-3 mb-1 text-xs">
                                    <span className="font-bold uppercase tracking-wide text-gray-600 truncate">
                                        {group.mealType ? `${t(`mealTypes.${group.mealType}`)} · ` : ''}
                                        {localizedName(group.name, group.nameEn, isEn)}
                                    </span>
                                    <span className="text-gray-500 shrink-0">{servingsLabel(group)}</span>
                                </div>
                            )}

                            {group.items.map((item) => {
                                const key = rowKey(group, groupIndex, item);
                                const checked = !unchecked.has(key);
                                const pieces = piecesText(item);
                                return (
                                    <label
                                        key={key}
                                        className={`grid grid-cols-[1.5rem_1fr_7.5rem_4.5rem] sm:grid-cols-[1.5rem_1fr_10rem_5rem] gap-2 sm:gap-3 items-center px-1 py-2 border-t border-gray-100 cursor-pointer ${
                                            checked ? '' : 'opacity-50'
                                        }`}
                                    >
                                        <input
                                            type="checkbox"
                                            checked={checked}
                                            onChange={() => toggleRow(key)}
                                            disabled={busy}
                                            className="w-4 h-4 accent-emerald-600"
                                        />
                                        <span className="min-w-0">
                                            <span className="block text-sm font-medium text-gray-800 truncate">
                                                {localizedName(item.name, item.nameEn, isEn)}
                                            </span>
                                            {pieces && <span className="block text-xs text-gray-500">{pieces}</span>}
                                        </span>
                                        <span className="text-xs sm:text-sm text-gray-600 min-w-0">
                                            <span className="block truncate">{stockText(item)}</span>
                                            <span
                                                className={`block text-xs ${
                                                    item.expiringSoon ? 'text-protein-700' : 'text-gray-500'
                                                }`}
                                            >
                                                {item.earliestExpiration
                                                    ? t('pantryConsume.until', {
                                                        date: formatShortDate(item.earliestExpiration, locale),
                                                    })
                                                    : t('pantryConsume.noDate')}
                                            </span>
                                        </span>
                                        <span className="text-right text-sm font-semibold text-gray-800">
                                            {formatNumber(Math.round(item.deductGrams), locale)} g
                                        </span>
                                    </label>
                                );
                            })}
                        </div>
                    ))}

                    {missingNames.length > 0 && (
                        <p className="text-sm text-gray-500 mt-3">
                            {t('pantryConsume.missing', { names: missingNames.join(', ') })}
                        </p>
                    )}
                </div>

                <div className="px-6 py-4 border-t border-gray-200 flex justify-end gap-2 shrink-0">
                    <button
                        type="button"
                        onClick={onCancel}
                        disabled={busy}
                        className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-200 hover:bg-gray-300 transition disabled:opacity-50 cursor-pointer"
                    >
                        {t('common.cancel')}
                    </button>
                    <button
                        type="button"
                        onClick={onSkip}
                        disabled={busy}
                        className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-200 hover:bg-gray-300 transition disabled:opacity-50 cursor-pointer"
                    >
                        {t('pantryConsume.skip')}
                    </button>
                    <button
                        type="button"
                        onClick={handleConfirm}
                        disabled={busy || checkedCount === 0}
                        className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition disabled:opacity-50 cursor-pointer"
                    >
                        {busy ? t('common.saving') : t('pantryConsume.confirm', { count: checkedCount })}
                    </button>
                </div>
            </div>
        </div>
    );
}
