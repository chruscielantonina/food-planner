import { useState, type ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import {
    parseAmount,
    round1,
    round2,
    toUnitAmount,
    unitLabelKey,
    type AmountSelection,
    type AmountUnit,
    type AmountUnitOption,
} from '../utils/amountUnits';

/** Calories and macronutrients of a given amount of food. */
export interface NutritionValues {
    /** Energy value in kcal. */
    calories: number;
    /** Protein in grams. */
    protein: number;
    /** Fat in grams. */
    fat: number;
    /** Carbohydrates in grams. */
    carbs: number;
}

/** Properties of the amount picker window. */
interface AmountPickerModalProps {
    /** Name of the meal or ingredient, shown in the header. */
    title: string;
    /** Additional text under the title. */
    subtitle?: string;
    /** Available units; the first one is the base unit (grams for ingredients, portions for meals). */
    options: AmountUnitOption[];
    /** Nutrition values of one base unit (one gram or one portion). */
    nutritionPerBase: NutritionValues;
    /** Unit selected at the start; the base unit when not given. */
    initialUnit?: AmountUnit;
    /** Amount entered at the start; 100 for grams and 1 for other units when not given. */
    initialAmount?: number;
    /** Exclusion warnings shown above the form. */
    warnings?: string[];
    /** Text of the confirm button. */
    confirmLabel: string;
    /** True while the parent is saving, which blocks the confirm button. */
    saving?: boolean;
    /** Optional extra fields shown above the buttons, e.g. a time field. */
    extra?: ReactNode;
    /** Called with the chosen unit and amount. */
    onConfirm: (selection: AmountSelection) => void;
    /** Closes the window without choosing an amount. */
    onClose: () => void;
}

/** Amounts offered as quick buttons for grams. */
const GRAM_PRESETS = [50, 100, 150, 200, 250];
/** Amounts offered as quick buttons for portions, pieces and packages. */
const UNIT_PRESETS = [0.5, 1, 1.5, 2, 3];

/**
 * Formats an amount without unnecessary decimal places.
 *
 * @param value - the amount to format
 * @returns the amount with at most two decimal places
 */
function formatAmount(value: number): string {
    return Number.isInteger(value) ? String(value) : String(round2(value));
}

/**
 * Window for choosing how much of a meal or an ingredient to add. The user picks a unit (grams, portions,
 * pieces or packages) and types the amount or clicks one of the suggested values. The nutrition values are
 * recalculated live for the chosen amount.
 */
export default function AmountPickerModal({
                                              title,
                                              subtitle,
                                              options,
                                              nutritionPerBase,
                                              initialUnit,
                                              initialAmount,
                                              warnings = [],
                                              confirmLabel,
                                              saving = false,
                                              extra,
                                              onConfirm,
                                              onClose,
                                          }: AmountPickerModalProps) {
    const { t } = useTranslation();

    /** Unit option selected when the window opens. */
    const startOption = options.find((o) => o.unit === initialUnit) ?? options[0];
    const [unit, setUnit] = useState<AmountUnit>(startOption.unit);
    /** Text typed in the amount field. */
    const [amountText, setAmountText] = useState(
        formatAmount(initialAmount ?? (startOption.unit === 'g' ? 100 : 1))
    );

    /** Option of the currently selected unit. */
    const option = options.find((o) => o.unit === unit) ?? options[0];
    /** Option of the base unit. */
    const baseOption = options[0];
    /** Amount parsed from the text field. */
    const amount = parseAmount(amountText);
    /** Chosen amount converted to the base unit. */
    const baseQty = amount * option.baseQty;
    /** Chosen amount in grams, or null when the unit has no known weight. */
    const grams = option.gramsPerUnit !== null && option.gramsPerUnit !== undefined
        ? amount * option.gramsPerUnit
        : null;
    /** Step of the plus and minus buttons. */
    const step = unit === 'g' ? 10 : 0.5;

    /** Returns the translated name of a unit. */
    const unitLabel = (u: AmountUnit) => t(unitLabelKey(u));

    /** Changes the unit and keeps the same quantity, e.g. 1 portion (30 g) becomes 30 g. */
    const changeUnit = (next: AmountUnitOption) => {
        if (next.unit === unit) return;
        const converted = baseQty > 0 ? toUnitAmount(baseQty, next) : 0;
        setUnit(next.unit);
        setAmountText(formatAmount(converted > 0 ? converted : next.unit === 'g' ? 100 : 1));
    };

    /** Increases or decreases the amount, but never below one step. */
    const changeBy = (delta: number) => {
        const next = Math.max(step, round2(amount + delta));
        setAmountText(formatAmount(next));
    };

    /**
     * Confirms the chosen amount. The event is stopped so that a form under this window is not submitted too.
     */
    const handleSubmit = (e: React.FormEvent) => {
        e.preventDefault();
        e.stopPropagation();
        if (amount <= 0 || saving) return;
        onConfirm({ unit, amount, baseQty });
    };

    /** Nutrition values of the chosen amount. */
    const nutrition = {
        calories: Math.round(nutritionPerBase.calories * baseQty),
        protein: round1(nutritionPerBase.protein * baseQty),
        fat: round1(nutritionPerBase.fat * baseQty),
        carbs: round1(nutritionPerBase.carbs * baseQty),
    };

    /** Quick amounts for the selected unit. */
    const presets = unit === 'g' ? GRAM_PRESETS : UNIT_PRESETS;

    return (
        <div
            onClick={(e) => {
                e.stopPropagation();
                if (e.target === e.currentTarget) onClose();
            }}
            className="fixed inset-0 z-[60] bg-black/40 flex items-center justify-center p-4"
        >
            <form
                onSubmit={handleSubmit}
                className="bg-white rounded-xl shadow-xl w-full max-w-sm flex flex-col overflow-hidden"
            >
                <div className="px-5 py-4 border-b border-gray-200 flex items-start justify-between gap-3">
                    <div className="min-w-0">
                        <h3 className="text-lg font-bold text-gray-800 break-words">{title}</h3>
                        {subtitle && <p className="text-xs text-gray-500 mt-0.5">{subtitle}</p>}
                    </div>
                    <button
                        type="button"
                        onClick={onClose}
                        aria-label={t('common.cancel')}
                        className="text-gray-400 hover:text-gray-700 text-2xl leading-none px-2 cursor-pointer"
                    >
                        ×
                    </button>
                </div>

                <div className="px-5 py-4 flex flex-col gap-4">
                    {warnings.length > 0 && (
                        <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-red-700 text-xs">
                            <span className="font-bold">{t('addEntry.warningPrefix')}</span>{' '}
                            {warnings.join(', ')}.
                        </div>
                    )}

                    {options.length > 1 && (
                        <div>
                            <span className="block text-xs font-bold text-gray-600 mb-1.5">
                                {t('amountPicker.unit')}
                            </span>
                            <div className="flex flex-wrap gap-1.5">
                                {options.map((opt) => {
                                    const active = opt.unit === unit;
                                    const showGrams =
                                        baseOption.unit === 'g' &&
                                        opt.unit !== 'g' &&
                                        opt.gramsPerUnit !== null &&
                                        opt.gramsPerUnit !== undefined;
                                    return (
                                        <button
                                            key={opt.unit}
                                            type="button"
                                            onClick={() => changeUnit(opt)}
                                            className={`px-3 py-1.5 rounded-full border text-sm transition cursor-pointer ${
                                                active
                                                    ? 'border-emerald-600 bg-emerald-600 text-white font-semibold'
                                                    : 'border-gray-300 text-gray-700 hover:border-emerald-400'
                                            }`}
                                        >
                                            {unitLabel(opt.unit)}
                                            {showGrams && (
                                                <span className={active ? 'text-emerald-100' : 'text-gray-400'}>
                                                    {' '}({round1(opt.gramsPerUnit as number)} g)
                                                </span>
                                            )}
                                        </button>
                                    );
                                })}
                            </div>
                        </div>
                    )}

                    <div>
                        <span className="block text-xs font-bold text-gray-600 mb-1.5">
                            {t('amountPicker.amount')}
                        </span>
                        <div className="flex items-center gap-2">
                            <button
                                type="button"
                                onClick={() => changeBy(-step)}
                                aria-label={t('amountPicker.less')}
                                className="w-10 h-10 shrink-0 rounded-lg border border-gray-300 text-lg font-bold text-gray-600 hover:border-emerald-500 hover:text-emerald-700 cursor-pointer"
                            >
                                −
                            </button>
                            <input
                                type="text"
                                inputMode="decimal"
                                autoFocus
                                value={amountText}
                                onChange={(e) => setAmountText(e.target.value)}
                                onFocus={(e) => e.target.select()}
                                className="min-w-0 flex-1 border border-gray-300 p-2 rounded-lg text-lg text-center font-semibold focus:outline-none focus:border-emerald-500"
                            />
                            <button
                                type="button"
                                onClick={() => changeBy(step)}
                                aria-label={t('amountPicker.more')}
                                className="w-10 h-10 shrink-0 rounded-lg border border-gray-300 text-lg font-bold text-gray-600 hover:border-emerald-500 hover:text-emerald-700 cursor-pointer"
                            >
                                +
                            </button>
                            <span className="w-14 shrink-0 text-sm text-gray-600">{unitLabel(unit)}</span>
                        </div>
                        <div className="flex flex-wrap gap-1.5 mt-2">
                            {presets.map((value) => (
                                <button
                                    key={value}
                                    type="button"
                                    onClick={() => setAmountText(formatAmount(value))}
                                    className={`px-2.5 py-1 rounded-md text-xs transition cursor-pointer ${
                                        amount === value
                                            ? 'bg-emerald-100 text-emerald-800 font-semibold'
                                            : 'bg-gray-100 text-gray-600 hover:bg-gray-200'
                                    }`}
                                >
                                    {value === 0.5 ? '½' : value === 1.5 ? '1½' : value}
                                </button>
                            ))}
                        </div>
                        {amount <= 0 && (
                            <p className="text-xs text-red-600 mt-1.5">{t('amountPicker.invalid')}</p>
                        )}
                    </div>

                    <div className="bg-emerald-50 border border-emerald-100 rounded-lg p-3 flex items-center justify-between gap-3">
                        <div className="text-xs text-gray-600">
                            {unit !== baseOption.unit && baseQty > 0 && (
                                <div className="mb-0.5">
                                    = {formatAmount(toUnitAmount(baseQty, baseOption))} {unitLabel(baseOption.unit)}
                                </div>
                            )}
                            {unit !== 'g' && unit === baseOption.unit && grams !== null && grams > 0 && (
                                <div className="mb-0.5">≈ {Math.round(grams)} g</div>
                            )}
                            <div>
                                {t('macros.proteinShort')} {nutrition.protein}g · {t('macros.fatShort')}{' '}
                                {nutrition.fat}g · {t('macros.carbsShort')} {nutrition.carbs}g
                            </div>
                        </div>
                        <div className="text-lg font-bold text-emerald-700 whitespace-nowrap">
                            {nutrition.calories} kcal
                        </div>
                    </div>

                    {extra}
                </div>

                <div className="px-5 py-3 border-t border-gray-200 bg-gray-50 flex justify-end gap-2">
                    <button
                        type="button"
                        onClick={onClose}
                        className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-200 hover:bg-gray-300 transition cursor-pointer"
                    >
                        {t('common.cancel')}
                    </button>
                    <button
                        type="submit"
                        disabled={amount <= 0 || saving}
                        className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition disabled:opacity-50 cursor-pointer"
                    >
                        {saving ? t('common.saving') : confirmLabel}
                    </button>
                </div>
            </form>
        </div>
    );
}
