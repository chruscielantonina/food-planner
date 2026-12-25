import { useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import axiosClient from '../api/axiosClient';
import AmountPickerModal from './AmountPickerModal';
import type { Ingredient } from '../types/ingredient';
import type { EntryIngredient, ScheduledMealIngredients } from '../types/calendar';
import {
    defaultIngredientSelection,
    ingredientUnitOptions,
    parseAmount,
    round1,
    round2,
    type AmountSelection,
} from '../utils/amountUnits';
import {
    approxPieces,
    entryNutrition,
    formatGrams,
    formatHalves,
    sameIngredients,
} from '../utils/entryIngredients';
import { matchesIngredientQuery } from '../utils/ingredientSearch';
import { localizedName } from '../utils/localizedName';

/** Unit of a meal's amount: portions or grams. */
type MealUnit = 'portion' | 'g';

/** Amount and ingredients confirmed by the user. */
export interface MealEntrySelection {
    /** Number of portions. */
    servings: number;
    /** Ingredients with their weights for one portion. */
    ingredients: EntryIngredient[];
}

/** Properties of the meal entry editor. */
interface MealEntryModalProps {
    /** Name of the meal, shown in the header. */
    title: string;
    /** Additional text under the title. */
    subtitle?: string;
    /** The entry's ingredients and its meal's recipe, as loaded from the server. */
    data: ScheduledMealIngredients;
    /** Number of portions at the start. */
    initialServings: number;
    /** Ingredients to start from when they were already changed in this dialog before. */
    initialIngredients?: EntryIngredient[];
    /** Exclusion warnings shown above the form, e.g. for a meal being added. */
    warnings?: string[];
    /** Text of the confirm button. */
    confirmLabel: string;
    /** True while the parent is saving, which blocks the confirm button. */
    saving?: boolean;
    /** Called with the chosen amount and ingredients. */
    onConfirm: (selection: MealEntrySelection) => void;
    /** Closes the window without changes. */
    onClose: () => void;
}

/** Amounts offered as quick buttons for grams. */
const GRAM_PRESETS = [50, 100, 150, 200, 250];
/** Amounts offered as quick buttons for portions. */
const PORTION_PRESETS = [0.5, 1, 1.5, 2, 3];
/** Maximum number of ingredients shown in the search results. */
const MAX_SEARCH_RESULTS = 8;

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
 * Window for editing a meal entry. The user sets the number of portions or grams and can change, add or remove
 * ingredients for this entry only. The recipe of the meal itself is never changed here.
 */
export default function MealEntryModal({
                                           title,
                                           subtitle,
                                           data,
                                           initialServings,
                                           initialIngredients,
                                           warnings = [],
                                           confirmLabel,
                                           saving = false,
                                           onConfirm,
                                           onClose,
                                       }: MealEntryModalProps) {
    const { t, i18n } = useTranslation();
    const isEn = i18n.language.startsWith('en');

    /** Current ingredients of the entry, with weights for one portion. */
    const [rows, setRows] = useState<EntryIngredient[]>(initialIngredients ?? data.ingredients);
    const [unit, setUnit] = useState<MealUnit>('portion');
    const [amountText, setAmountText] = useState(formatAmount(round2(initialServings)));
    /** Text typed in one ingredient field, kept while the field has focus. */
    const [editing, setEditing] = useState<{ id: string; text: string } | null>(null);

    const [searchOpen, setSearchOpen] = useState(false);
    const [query, setQuery] = useState('');
    /** Ingredients to search in, loaded when the search is opened for the first time. */
    const [catalog, setCatalog] = useState<Ingredient[] | null>(null);
    /** Ingredient picked from the search results, waiting for its amount. */
    const [pickingIngredient, setPickingIngredient] = useState<Ingredient | null>(null);

    /** Weight of one portion in grams. */
    const portionWeight = rows.reduce((sum, row) => sum + row.gramsPerServing, 0);
    const amount = parseAmount(amountText);
    /** Chosen amount converted to portions. */
    const servings =
        unit === 'portion' ? amount : portionWeight > 0 ? round2(amount / portionWeight) : 0;
    /** Step of the plus and minus buttons. */
    const step = unit === 'g' ? 10 : 0.5;

    /** Ingredients of the original recipe by id, used to compare them with the entry. */
    const recipeById = useMemo(
        () => new Map(data.recipe.map((item) => [item.ingredientId, item])),
        [data.recipe]
    );
    /** True when the ingredients differ from the original recipe. */
    const changedFromRecipe = !sameIngredients(rows, data.recipe);
    /** Nutrition values of the chosen amount. */
    const nutrition = entryNutrition(rows, servings);

    /** Returns the translated name of a unit. */
    const unitLabel = (u: MealUnit) => (u === 'portion' ? t('units.portion') : t('units.g'));

    /** Applies a new ingredient list. When the amount is in grams, it follows the new weight. */
    const updateRows = (next: EntryIngredient[]) => {
        if (unit === 'g' && servings > 0) {
            const nextWeight = next.reduce((sum, row) => sum + row.gramsPerServing, 0);
            setAmountText(formatAmount(round1(nextWeight * servings)));
        }
        setRows(next);
    };

    /** Changes the unit and keeps the same quantity of the meal. */
    const changeUnit = (next: MealUnit) => {
        if (next === unit || portionWeight <= 0) return;
        if (next === 'g') {
            setAmountText(formatAmount(round1((servings > 0 ? servings : 1) * portionWeight)));
        } else {
            setAmountText(formatAmount(servings > 0 ? servings : 1));
        }
        setUnit(next);
    };

    /** Increases or decreases the amount, but never below one step. */
    const changeBy = (delta: number) => {
        setAmountText(formatAmount(Math.max(step, round2(amount + delta))));
    };

    /**
     * Changes the weight of an ingredient. The typed value is for the whole entry, and the list keeps the
     * weight for one portion.
     */
    const changeRowGrams = (ingredientId: string, text: string) => {
        setEditing({ id: ingredientId, text });
        const grams = parseAmount(text);
        if (grams <= 0 || servings <= 0) return;
        updateRows(
            rows.map((row) =>
                row.ingredientId === ingredientId ? { ...row, gramsPerServing: grams / servings } : row
            )
        );
    };

    /** Removes an ingredient; the last one always stays. */
    const removeRow = (ingredientId: string) => {
        if (rows.length <= 1) return;
        updateRows(rows.filter((row) => row.ingredientId !== ingredientId));
    };

    /** Opens the ingredient search and loads the ingredients when needed. */
    const openSearch = async () => {
        setSearchOpen(true);
        if (catalog) return;
        try {
            const res = await axiosClient.get<Ingredient[]>('/ingredients');
            setCatalog(res.data);
        } catch {
            setCatalog([]);
        }
    };

    /** Ingredients that match the search text and are not in the entry yet. */
    const searchResults = useMemo(() => {
        if (!catalog) return [];
        const used = new Set(rows.map((row) => row.ingredientId));
        return catalog
            .filter((ing) => !used.has(ing.id) && matchesIngredientQuery(ing, query))
            .slice(0, MAX_SEARCH_RESULTS);
    }, [catalog, rows, query]);

    /**
     * Adds an ingredient. The chosen amount is for the whole entry, so it is divided by the number of portions.
     */
    const addIngredient = (ingredient: Ingredient, selection: AmountSelection) => {
        setPickingIngredient(null);
        if (selection.baseQty <= 0 || servings <= 0) return;
        updateRows([
            ...rows,
            {
                ingredientId: ingredient.id,
                name: ingredient.name,
                nameEn: ingredient.nameEn,
                gramsPerServing: selection.baseQty / servings,
                calories100g: ingredient.calories100g ?? 0,
                protein100g: ingredient.protein100g ?? 0,
                fats100g: ingredient.fats100g ?? 0,
                carbs100g: ingredient.carbs100g ?? 0,
                pieceWeightG: ingredient.pieceWeightG,
            },
        ]);
        setSearchOpen(false);
        setQuery('');
    };

    /** Confirms the amount and ingredients, without submitting a form under this window. */
    const handleSubmit = (e: React.FormEvent) => {
        e.preventDefault();
        e.stopPropagation();
        if (servings <= 0 || rows.length === 0 || saving) return;
        onConfirm({ servings, ingredients: rows });
    };

    /** Quick amounts for the selected unit. */
    const presets = unit === 'g' ? GRAM_PRESETS : PORTION_PRESETS;

    return (
        <>
            <div
                onClick={(e) => {
                    e.stopPropagation();
                    if (e.target === e.currentTarget) onClose();
                }}
                className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4"
            >
                <form
                    onSubmit={handleSubmit}
                    className="bg-white rounded-xl shadow-xl w-full max-w-md max-h-[calc(100vh-2rem)] flex flex-col overflow-hidden"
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

                    <div className="px-5 py-4 flex flex-col gap-4 overflow-y-auto">
                        {warnings.length > 0 && (
                            <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-red-700 text-xs">
                                <span className="font-bold">{t('addEntry.warningPrefix')}</span>{' '}
                                {warnings.join(', ')}.
                            </div>
                        )}

                        {portionWeight > 0 && (
                            <div>
                                <span className="block text-xs font-bold text-gray-600 mb-1.5">
                                    {t('amountPicker.unit')}
                                </span>
                                <div className="flex flex-wrap gap-1.5">
                                    {(['portion', 'g'] as MealUnit[]).map((u) => (
                                        <button
                                            key={u}
                                            type="button"
                                            onClick={() => changeUnit(u)}
                                            className={`px-3 py-1.5 rounded-full border text-sm transition cursor-pointer ${
                                                u === unit
                                                    ? 'border-emerald-600 bg-emerald-600 text-white font-semibold'
                                                    : 'border-gray-300 text-gray-700 hover:border-emerald-400'
                                            }`}
                                        >
                                            {unitLabel(u)}
                                        </button>
                                    ))}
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

                        <div>
                            <div className="flex items-center justify-between gap-2 mb-1.5">
                                <span className="text-xs font-bold text-gray-600">
                                    {t('entryIngredients.title')}
                                </span>
                                {changedFromRecipe && (
                                    <button
                                        type="button"
                                        onClick={() => {
                                            setEditing(null);
                                            updateRows(data.recipe);
                                        }}
                                        className="text-xs font-semibold text-emerald-700 hover:underline cursor-pointer"
                                    >
                                        {t('entryIngredients.restore')}
                                    </button>
                                )}
                            </div>

                            <div className="border border-gray-200 rounded-lg divide-y divide-gray-100">
                                {rows.map((row) => {
                                    const total = row.gramsPerServing * servings;
                                    const recipeItem = recipeById.get(row.ingredientId);
                                    const changed =
                                        !recipeItem ||
                                        Math.abs(recipeItem.gramsPerServing - row.gramsPerServing) > 0.05;
                                    const kcal = Math.round((row.calories100g * total) / 100);
                                    const pieces = approxPieces(total, row.pieceWeightG);
                                    const name = localizedName(row.name, row.nameEn, isEn);
                                    return (
                                        <div key={row.ingredientId} className="flex items-center gap-2 px-3 py-2">
                                            <div className="min-w-0 flex-1">
                                                <div className="text-sm text-gray-800 truncate">{name}</div>
                                                <div className="text-xs text-gray-500">
                                                    {kcal} kcal
                                                    {pieces !== null && (
                                                        <span>
                                                            {' '}
                                                            · ≈ {formatHalves(pieces)} {t('ingredients.unitPiece')}
                                                        </span>
                                                    )}
                                                    {changed && recipeItem && (
                                                        <span>
                                                            {' '}
                                                            ·{' '}
                                                            {t('entryIngredients.inRecipe', {
                                                                grams: formatGrams(
                                                                    recipeItem.gramsPerServing * servings
                                                                ),
                                                            })}
                                                        </span>
                                                    )}
                                                </div>
                                            </div>
                                            <label
                                                className={`flex items-center border rounded-lg overflow-hidden focus-within:border-emerald-500 ${
                                                    changed ? 'border-emerald-500' : 'border-gray-300'
                                                }`}
                                            >
                                                <input
                                                    type="text"
                                                    inputMode="decimal"
                                                    aria-label={name}
                                                    disabled={servings <= 0}
                                                    value={
                                                        editing?.id === row.ingredientId
                                                            ? editing.text
                                                            : formatGrams(total)
                                                    }
                                                    onChange={(e) => changeRowGrams(row.ingredientId, e.target.value)}
                                                    onFocus={(e) => {
                                                        setEditing({ id: row.ingredientId, text: formatGrams(total) });
                                                        e.target.select();
                                                    }}
                                                    onBlur={() => setEditing(null)}
                                                    className={`w-14 py-1 pr-1 text-right text-sm font-semibold bg-transparent focus:outline-none ${
                                                        changed ? 'text-emerald-700' : 'text-gray-800'
                                                    }`}
                                                />
                                                <span className="pr-2 text-sm text-gray-500">{t('units.g')}</span>
                                            </label>
                                            <button
                                                type="button"
                                                onClick={() => removeRow(row.ingredientId)}
                                                disabled={rows.length <= 1}
                                                title={t('entryIngredients.remove')}
                                                aria-label={t('entryIngredients.remove')}
                                                className="text-gray-400 hover:text-red-600 text-lg leading-none px-1 cursor-pointer disabled:opacity-30 disabled:cursor-default disabled:hover:text-gray-400"
                                            >
                                                ×
                                            </button>
                                        </div>
                                    );
                                })}
                            </div>

                            {searchOpen ? (
                                <div className="mt-2 border border-gray-200 rounded-lg overflow-hidden">
                                    <input
                                        type="text"
                                        autoFocus
                                        value={query}
                                        onChange={(e) => setQuery(e.target.value)}
                                        onKeyDown={(e) => {
                                            if (e.key === 'Enter') {
                                                e.preventDefault();
                                                if (searchResults[0]) setPickingIngredient(searchResults[0]);
                                            }
                                            if (e.key === 'Escape') {
                                                e.preventDefault();
                                                setSearchOpen(false);
                                                setQuery('');
                                            }
                                        }}
                                        placeholder={t('entryIngredients.searchPlaceholder')}
                                        className="w-full px-3 py-2 text-sm border-b border-gray-200 focus:outline-none"
                                    />
                                    <div className="max-h-48 overflow-y-auto divide-y divide-gray-100">
                                        {catalog && searchResults.length === 0 && (
                                            <p className="px-3 py-2 text-xs text-gray-500">
                                                {t('entryIngredients.noResults')}
                                            </p>
                                        )}
                                        {searchResults.map((ing) => (
                                            <button
                                                key={ing.id}
                                                type="button"
                                                onClick={() => setPickingIngredient(ing)}
                                                className="w-full px-3 py-2 text-left text-sm flex items-center justify-between gap-2 hover:bg-gray-50 cursor-pointer"
                                            >
                                                <span className="min-w-0 truncate text-gray-800">
                                                    {localizedName(ing.name, ing.nameEn, isEn)}
                                                    {ing.brand && (
                                                        <span className="text-xs text-gray-500 ml-1">({ing.brand})</span>
                                                    )}
                                                </span>
                                                <span className="text-xs text-gray-500 shrink-0">
                                                    {Math.round(ing.calories100g ?? 0)} kcal / 100 g
                                                </span>
                                            </button>
                                        ))}
                                    </div>
                                </div>
                            ) : (
                                <button
                                    type="button"
                                    onClick={openSearch}
                                    disabled={servings <= 0}
                                    className="mt-2 w-full border border-dashed border-gray-300 rounded-lg py-2 text-sm font-medium text-gray-600 hover:border-emerald-500 hover:text-emerald-700 transition cursor-pointer disabled:opacity-50"
                                >
                                    + {t('entryIngredients.add')}
                                </button>
                            )}
                        </div>

                        <div className="bg-emerald-50 border border-emerald-100 rounded-lg p-3 flex items-center justify-between gap-3">
                            <div className="text-xs text-gray-600">
                                {unit === 'portion' && nutrition.grams > 0 && (
                                    <div className="mb-0.5">≈ {Math.round(nutrition.grams)} g</div>
                                )}
                                {unit === 'g' && servings > 0 && (
                                    <div className="mb-0.5">
                                        = {formatAmount(servings)} {t('units.portion')}
                                    </div>
                                )}
                                <div>
                                    {t('macros.proteinShort')} {round1(nutrition.protein)}g · {t('macros.fatShort')}{' '}
                                    {round1(nutrition.fat)}g · {t('macros.carbsShort')} {round1(nutrition.carbs)}g
                                </div>
                            </div>
                            <div className="text-lg font-bold text-emerald-700 whitespace-nowrap">
                                {Math.round(nutrition.calories)} kcal
                            </div>
                        </div>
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
                            disabled={servings <= 0 || saving}
                            className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition disabled:opacity-50 cursor-pointer"
                        >
                            {saving ? t('common.saving') : confirmLabel}
                        </button>
                    </div>
                </form>
            </div>

            {pickingIngredient && (
                <AmountPickerModal
                    key={pickingIngredient.id}
                    title={localizedName(pickingIngredient.name, pickingIngredient.nameEn, isEn)}
                    subtitle={`${Math.round(pickingIngredient.calories100g ?? 0)} kcal / 100 g`}
                    options={ingredientUnitOptions(pickingIngredient)}
                    nutritionPerBase={{
                        calories: (pickingIngredient.calories100g ?? 0) / 100,
                        protein: (pickingIngredient.protein100g ?? 0) / 100,
                        fat: (pickingIngredient.fats100g ?? 0) / 100,
                        carbs: (pickingIngredient.carbs100g ?? 0) / 100,
                    }}
                    initialUnit={defaultIngredientSelection(ingredientUnitOptions(pickingIngredient)).unit}
                    initialAmount={defaultIngredientSelection(ingredientUnitOptions(pickingIngredient)).amount}
                    confirmLabel={t('amountPicker.addToMeal')}
                    onConfirm={(selection) => addIngredient(pickingIngredient, selection)}
                    onClose={() => setPickingIngredient(null)}
                />
            )}
        </>
    );
}
