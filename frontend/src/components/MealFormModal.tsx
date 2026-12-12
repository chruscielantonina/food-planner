import { useState, useEffect, useMemo, useRef } from 'react';
import { useTranslation } from 'react-i18next';
import axios from 'axios';
import axiosClient from '../api/axiosClient';
import type { Ingredient } from '../types/ingredient';
import type { Meal, MealIngredientRequest, MealRequest } from '../types/meal';
import TagSelector from './TagSelector';
import IngredientFormModal from './IngredientFormModal';

interface MealFormModalProps {
    meal?: Meal;
    onClose: () => void;
    onSaved: (meal: Meal) => void;
}

type IngredientUnit = 'g' | 'package' | 'serving' | 'piece';

interface SelectedIngredientRow {
    ingredient: Ingredient;
    amount: string;
    unit: IngredientUnit;
}

interface RecipeStepRow {
    // Local key that keeps React rows stable while steps are reordered
    key: number;
    text: string;
}

const MAX_RECIPE_STEPS = 50;

function formatNumber(value: number | null | undefined): string {
    if (value === null || value === undefined) return '0';
    return Number.isInteger(value) ? String(value) : String(Math.round(value * 10) / 10);
}

function getUnitWeightG(ingredient: Ingredient, unit: IngredientUnit): number {
    if (unit === 'package' && ingredient.packageWeightG && ingredient.packageWeightG > 0) {
        return ingredient.packageWeightG;
    }
    if (unit === 'serving' && ingredient.servingWeightG && ingredient.servingWeightG > 0) {
        return ingredient.servingWeightG;
    }
    if (unit === 'piece' && ingredient.pieceWeightG && ingredient.pieceWeightG > 0) {
        return ingredient.pieceWeightG;
    }
    return 1;
}

function getAvailableUnits(ingredient: Ingredient): { unit: IngredientUnit; weightG: number }[] {
    const units: { unit: IngredientUnit; weightG: number }[] = [{ unit: 'g', weightG: 1 }];
    if (ingredient.pieceWeightG && ingredient.pieceWeightG > 0) {
        units.push({ unit: 'piece', weightG: ingredient.pieceWeightG });
    }
    if (ingredient.servingWeightG && ingredient.servingWeightG > 0) {
        units.push({ unit: 'serving', weightG: ingredient.servingWeightG });
    }
    if (ingredient.packageWeightG && ingredient.packageWeightG > 0) {
        units.push({ unit: 'package', weightG: ingredient.packageWeightG });
    }
    return units;
}

function getDefaultUnitAndAmount(ingredient: Ingredient): { unit: IngredientUnit; amount: string } {
    if (ingredient.pieceWeightG && ingredient.pieceWeightG > 0) {
        return { unit: 'piece', amount: '1' };
    }
    if (ingredient.servingWeightG && ingredient.servingWeightG > 0) {
        return { unit: 'serving', amount: '1' };
    }
    if (ingredient.packageWeightG && ingredient.packageWeightG > 0) {
        return { unit: 'package', amount: '1' };
    }
    return { unit: 'g', amount: '100' };
}

function rowToWeightG(row: SelectedIngredientRow): number {
    const parsed = Number(row.amount.trim().replace(',', '.'));
    if (!Number.isFinite(parsed) || parsed <= 0) return 0;
    return parsed * getUnitWeightG(row.ingredient, row.unit);
}

export default function MealFormModal({ meal, onClose, onSaved }: MealFormModalProps) {
    const { t, i18n } = useTranslation();
    const isEn = i18n.language.startsWith('en');
    const isEdit = Boolean(meal);

    const [name, setName] = useState(meal?.name ?? '');
    const [nameEn, setNameEn] = useState(meal?.nameEn ?? '');
    const [recipeSteps, setRecipeSteps] = useState<RecipeStepRow[]>(() =>
        (meal?.recipeSteps ?? []).map((text, index) => ({ key: index, text }))
    );
    // Next free key for newly added steps (saved steps use keys 0..n-1)
    const stepKeyRef = useRef(meal?.recipeSteps?.length ?? 0);
    const [defaultServings, setDefaultServings] = useState(
        meal ? String(meal.defaultServings) : '1'
    );
    const [selectedIngredients, setSelectedIngredients] = useState<SelectedIngredientRow[]>(
        meal
            ? meal.ingredients.map((mi) => ({
                ingredient: mi.ingredient,
                amount: String(mi.weightG),
                unit: 'g',
            }))
            : []
    );
    const [leadingIngredientId, setLeadingIngredientId] = useState<string | null>(
        meal?.leadingIngredientId ?? null
    );
    const [selectedTagIds, setSelectedTagIds] = useState<string[]>(
        meal ? meal.tags.map((tag) => tag.id) : []
    );

    const [availableIngredients, setAvailableIngredients] = useState<Ingredient[]>([]);
    const [ingredientSearch, setIngredientSearch] = useState('');
    const [loadingIngredients, setLoadingIngredients] = useState(true);
    const [showNewIngredientModal, setShowNewIngredientModal] = useState(false);

    const [saving, setSaving] = useState(false);
    const [error, setError] = useState('');

    useEffect(() => {
        const fetchIngredients = async () => {
            try {
                const res = await axiosClient.get<Ingredient[]>('/ingredients');
                setAvailableIngredients(res.data);

                // Refresh unit weights for ingredients already saved in the edited meal
                const byId = new Map(res.data.map((ing) => [ing.id, ing]));
                setSelectedIngredients((prev) =>
                    prev.map((row) => {
                        const fresh = byId.get(row.ingredient.id);
                        return fresh ? { ...row, ingredient: fresh } : row;
                    })
                );
            } catch {
                setError(t('ingredients.loadError'));
            } finally {
                setLoadingIngredients(false);
            }
        };
        fetchIngredients();
    }, [t]);

    const getIngredientName = (ing: Ingredient) =>
        isEn && ing.nameEn ? ing.nameEn : ing.name;

    const getUnitLabel = (unit: IngredientUnit) => {
        switch (unit) {
            case 'package':
                return t('ingredients.unitPackage');
            case 'serving':
                return t('ingredients.unitServing');
            case 'piece':
                return t('ingredients.unitPiece');
            default:
                return t('ingredients.unitG');
        }
    };

    const filteredAvailable = useMemo(() => {
        const selectedIds = new Set(selectedIngredients.map((row) => row.ingredient.id));
        const query = ingredientSearch.trim().toLowerCase();
        return availableIngredients
            .filter((ing) => !selectedIds.has(ing.id))
            .filter((ing) => {
                if (!query) return true;
                return (
                    ing.name.toLowerCase().includes(query) ||
                    (ing.nameEn?.toLowerCase().includes(query) ?? false) ||
                    (ing.brand?.toLowerCase().includes(query) ?? false)
                );
            })
            .sort((a, b) => {
                if (a.verified !== b.verified) return Number(b.verified) - Number(a.verified);
                return getIngredientName(a).localeCompare(getIngredientName(b));
            });
    }, [availableIngredients, selectedIngredients, ingredientSearch, isEn]);

    const handleAddIngredient = (ingredient: Ingredient) => {
        const { unit, amount } = getDefaultUnitAndAmount(ingredient);
        setSelectedIngredients((prev) => [...prev, { ingredient, amount, unit }]);
        setIngredientSearch('');
    };

    const handleAmountChange = (ingredientId: string, amount: string) => {
        setSelectedIngredients((prev) =>
            prev.map((row) =>
                row.ingredient.id === ingredientId ? { ...row, amount } : row
            )
        );
    };

    const handleUnitChange = (ingredientId: string, newUnit: IngredientUnit) => {
        setSelectedIngredients((prev) =>
            prev.map((row) => {
                if (row.ingredient.id !== ingredientId) return row;
                const currentGrams = rowToWeightG(row);
                const newUnitG = getUnitWeightG(row.ingredient, newUnit);

                if (currentGrams > 0) {
                    const converted =
                        newUnit === 'g'
                            ? Math.round(currentGrams * 10) / 10
                            : Math.round((currentGrams / newUnitG) * 100) / 100;
                    return {
                        ...row,
                        unit: newUnit,
                        amount: converted > 0 ? String(converted) : '1',
                    };
                }

                return {
                    ...row,
                    unit: newUnit,
                    amount: newUnit === 'g' ? '100' : '1',
                };
            })
        );
    };

    const handleRemoveIngredient = (ingredientId: string) => {
        setSelectedIngredients((prev) =>
            prev.filter((row) => row.ingredient.id !== ingredientId)
        );
        if (leadingIngredientId === ingredientId) {
            setLeadingIngredientId(null);
        }
    };

    const handleAddStep = () => {
        setRecipeSteps((prev) =>
            prev.length >= MAX_RECIPE_STEPS ? prev : [...prev, { key: stepKeyRef.current++, text: '' }]
        );
    };

    const handleStepChange = (key: number, text: string) => {
        setRecipeSteps((prev) => prev.map((step) => (step.key === key ? { ...step, text } : step)));
    };

    const handleRemoveStep = (key: number) => {
        setRecipeSteps((prev) => prev.filter((step) => step.key !== key));
    };

    const handleMoveStep = (index: number, direction: -1 | 1) => {
        setRecipeSteps((prev) => {
            const target = index + direction;
            if (target < 0 || target >= prev.length) return prev;
            const next = [...prev];
            [next[index], next[target]] = [next[target], next[index]];
            return next;
        });
    };

    const totals = useMemo(() => {
        return selectedIngredients.reduce(
            (acc, row) => {
                const weight = rowToWeightG(row);
                if (weight <= 0) return acc;
                const factor = weight / 100;
                acc.calories += (row.ingredient.calories100g ?? 0) * factor;
                acc.protein += (row.ingredient.protein100g ?? 0) * factor;
                acc.fats += (row.ingredient.fats100g ?? 0) * factor;
                acc.carbs += (row.ingredient.carbs100g ?? 0) * factor;
                return acc;
            },
            { calories: 0, protein: 0, fats: 0, carbs: 0 }
        );
    }, [selectedIngredients]);

    const servingsNum = Math.max(1, parseInt(defaultServings, 10) || 1);

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');

        const trimmedName = name.trim();
        if (!trimmedName) {
            setError(t('meals.nameRequired'));
            return;
        }

        const parsedServings = parseInt(defaultServings, 10);
        if (!Number.isFinite(parsedServings) || parsedServings < 1) {
            setError(t('meals.servingsInvalid'));
            return;
        }

        const parsedIngredients: MealIngredientRequest[] = [];
        for (const row of selectedIngredients) {
            const w = Math.round(rowToWeightG(row) * 100) / 100;
            if (!Number.isFinite(w) || w <= 0) {
                setError(t('meals.weightInvalid'));
                return;
            }
            parsedIngredients.push({
                ingredientId: row.ingredient.id,
                weightG: w,
            });
        }

        const payload: MealRequest = {
            name: trimmedName,
            nameEn: nameEn.trim() || null,
            defaultServings: parsedServings,
            parentMealId: meal?.parentMealId ?? null,
            leadingIngredientId,
            ingredients: parsedIngredients,
            tagIds: selectedTagIds,
            recipeSteps: recipeSteps.map((step) => step.text.trim()).filter(Boolean),
        };

        setSaving(true);
        try {
            const response = isEdit
                ? await axiosClient.put<Meal>(`/meals/${meal!.id}`, payload)
                : await axiosClient.post<Meal>('/meals', payload);
            onSaved(response.data);
        } catch (err) {
            if (axios.isAxiosError(err) && err.response?.status === 403) {
                setError(t('meals.forbiddenError'));
            } else {
                setError(t('meals.saveError'));
            }
        } finally {
            setSaving(false);
        }
    };

    const showPickerList =
        loadingIngredients ||
        filteredAvailable.length > 0 ||
        ingredientSearch.trim() !== '' ||
        selectedIngredients.length === 0;

    return (
        <div
            onClick={onClose}
            className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4"
        >
            <div
                onClick={(e) => e.stopPropagation()}
                className="bg-white rounded-xl shadow-xl w-full max-w-2xl max-h-[90vh] flex flex-col overflow-hidden"
            >
                <div className="px-6 py-4 border-b border-gray-200 flex items-center justify-between">
                    <h3 className="text-xl font-bold text-emerald-600">
                        {isEdit ? t('meals.editTitle') : t('meals.createTitle')}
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
                    className="p-6 flex flex-col gap-5 overflow-y-auto"
                >
                    {error && (
                        <p className="text-red-600 text-sm bg-red-50 border border-red-200 rounded p-2.5">
                            {error}
                        </p>
                    )}

                    <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
                        <div className="sm:col-span-2 flex flex-col gap-1">
                            <label className="text-sm font-bold text-gray-700">
                                {t('meals.nameLabel')} *
                            </label>
                            <input
                                type="text"
                                value={name}
                                onChange={(e) => setName(e.target.value)}
                                placeholder={t('meals.namePlaceholder')}
                                required
                                className="border border-gray-300 p-2 rounded text-sm focus:outline-none focus:border-emerald-500"
                            />
                        </div>

                        <div className="flex flex-col gap-1">
                            <label className="text-sm font-bold text-gray-700">
                                {t('meals.servingsLabel')} *
                            </label>
                            <input
                                type="number"
                                min={1}
                                step={1}
                                value={defaultServings}
                                onChange={(e) => setDefaultServings(e.target.value)}
                                required
                                className="border border-gray-300 p-2 rounded text-sm focus:outline-none focus:border-emerald-500"
                            />
                        </div>
                    </div>

                    <div className="flex flex-col gap-1">
                        <label className="text-sm font-bold text-gray-700">
                            {t('meals.nameEnLabel')}
                        </label>
                        <input
                            type="text"
                            value={nameEn}
                            onChange={(e) => setNameEn(e.target.value)}
                            placeholder={t('meals.nameEnPlaceholder')}
                            maxLength={255}
                            className="border border-gray-300 p-2 rounded text-sm focus:outline-none focus:border-emerald-500"
                        />
                    </div>

                    <div className="flex flex-col gap-2">
                        <div className="flex items-center justify-between gap-2">
                            <label className="text-sm font-bold text-gray-700">
                                {t('meals.ingredientsLabel')}
                            </label>
                            <button
                                type="button"
                                onClick={() => setShowNewIngredientModal(true)}
                                className="text-xs font-semibold text-emerald-700 hover:underline cursor-pointer"
                            >
                                + {t('ingredients.add')}
                            </button>
                        </div>

                        <input
                            type="text"
                            value={ingredientSearch}
                            onChange={(e) => setIngredientSearch(e.target.value)}
                            placeholder={t('meals.searchIngredientPlaceholder')}
                            className="w-full border border-gray-300 p-2 rounded text-sm focus:outline-none focus:border-emerald-500"
                        />

                        {showPickerList && (
                            <div className="border border-gray-200 rounded divide-y divide-gray-100 max-h-40 overflow-y-auto bg-gray-50">
                                {loadingIngredients ? (
                                    <p className="p-2.5 text-xs text-gray-500 text-center">
                                        {t('common.loading')}
                                    </p>
                                ) : filteredAvailable.length === 0 ? (
                                    <p className="p-2.5 text-xs text-gray-500 text-center">
                                        {t('ingredients.empty')}
                                    </p>
                                ) : (
                                    filteredAvailable.map((ing) => (
                                        <button
                                            key={ing.id}
                                            type="button"
                                            onClick={() => handleAddIngredient(ing)}
                                            className="w-full text-left px-3 py-2 text-sm hover:bg-emerald-50 flex items-center justify-between gap-2 transition cursor-pointer"
                                        >
                                            <span>
                                                <span className="font-medium text-gray-800">
                                                    {getIngredientName(ing)}
                                                </span>
                                                {ing.brand && (
                                                    <span className="text-xs text-gray-500 ml-1">
                                                        ({ing.brand})
                                                    </span>
                                                )}
                                            </span>
                                            <span className="text-xs text-emerald-700 font-semibold shrink-0">
                                                + {formatNumber(ing.calories100g)} kcal/100g
                                            </span>
                                        </button>
                                    ))
                                )}
                            </div>
                        )}

                        {selectedIngredients.length === 0 ? (
                            <p className="text-xs text-gray-400 italic py-1">
                                {t('meals.noIngredientsSelected')}
                            </p>
                        ) : (
                            <div className="flex flex-col divide-y divide-gray-200 border border-gray-200 rounded">
                                {selectedIngredients.map((row) => {
                                    const isLeading = leadingIngredientId === row.ingredient.id;
                                    const availableUnits = getAvailableUnits(row.ingredient);
                                    const weightG = rowToWeightG(row);
                                    const kcal =
                                        ((row.ingredient.calories100g ?? 0) * weightG) / 100;

                                    return (
                                        <div
                                            key={row.ingredient.id}
                                            className="p-2.5 flex flex-wrap items-center justify-between gap-2"
                                        >
                                            <div className="flex flex-col min-w-0 flex-1">
                                                <span className="text-sm font-medium text-gray-800 truncate">
                                                    {getIngredientName(row.ingredient)}
                                                    {row.ingredient.brand && (
                                                        <span className="text-xs text-gray-500 ml-1">
                                                            ({row.ingredient.brand})
                                                        </span>
                                                    )}
                                                </span>
                                                <span className="text-xs text-gray-500">
                                                    {row.unit !== 'g' && `${formatNumber(weightG)} g · `}
                                                    {formatNumber(kcal)} kcal
                                                </span>
                                            </div>

                                            <div className="flex items-center gap-2 shrink-0">
                                                <div className="flex items-center gap-1">
                                                    <input
                                                        type="number"
                                                        min="0.01"
                                                        step="any"
                                                        value={row.amount}
                                                        onChange={(e) =>
                                                            handleAmountChange(
                                                                row.ingredient.id,
                                                                e.target.value
                                                            )
                                                        }
                                                        className="w-20 border border-gray-300 p-1 rounded text-sm text-right focus:outline-none focus:border-emerald-500"
                                                        required
                                                    />
                                                    {availableUnits.length > 1 ? (
                                                        <select
                                                            value={row.unit}
                                                            onChange={(e) =>
                                                                handleUnitChange(
                                                                    row.ingredient.id,
                                                                    e.target.value as IngredientUnit
                                                                )
                                                            }
                                                            className="border border-gray-300 bg-white p-1 rounded text-xs text-gray-700 focus:outline-none focus:border-emerald-500 cursor-pointer"
                                                        >
                                                            {availableUnits.map((opt) => (
                                                                <option
                                                                    key={opt.unit}
                                                                    value={opt.unit}
                                                                >
                                                                    {opt.unit === 'g'
                                                                        ? getUnitLabel('g')
                                                                        : `${getUnitLabel(opt.unit)} (${formatNumber(opt.weightG)}g)`}
                                                                </option>
                                                            ))}
                                                        </select>
                                                    ) : (
                                                        <span className="text-xs text-gray-500 px-1">
                                                            {getUnitLabel('g')}
                                                        </span>
                                                    )}
                                                </div>

                                                <button
                                                    type="button"
                                                    onClick={() =>
                                                        setLeadingIngredientId(
                                                            isLeading ? null : row.ingredient.id
                                                        )
                                                    }
                                                    title={t('meals.leadingHint')}
                                                    className={`text-xs px-2 py-1 rounded border transition cursor-pointer ${
                                                        isLeading
                                                            ? 'bg-amber-100 border-amber-400 text-amber-800 font-semibold'
                                                            : 'bg-white border-gray-300 text-gray-600 hover:border-amber-400'
                                                    }`}
                                                >
                                                    ★ {t('meals.leadingShort')}
                                                </button>

                                                <button
                                                    type="button"
                                                    onClick={() =>
                                                        handleRemoveIngredient(row.ingredient.id)
                                                    }
                                                    className="text-xs text-red-600 hover:underline px-1 cursor-pointer"
                                                >
                                                    {t('meals.removeIngredient')}
                                                </button>
                                            </div>
                                        </div>
                                    );
                                })}
                            </div>
                        )}

                        {selectedIngredients.length > 0 && (
                            <div className="bg-emerald-50 border border-emerald-100 rounded-lg p-3 text-xs flex flex-col gap-1">
                                <div className="flex flex-wrap justify-between gap-2">
                                    <span className="font-semibold text-gray-700">
                                        {t('meals.perServing')}:
                                    </span>
                                    <span className="text-gray-700">
                                        <strong className="text-emerald-700">
                                            {formatNumber(totals.calories / servingsNum)} kcal
                                        </strong>{' '}
                                        · {t('macros.proteinShort')}:{' '}
                                        {formatNumber(totals.protein / servingsNum)}g ·{' '}
                                        {t('macros.fatShort')}:{' '}
                                        {formatNumber(totals.fats / servingsNum)}g ·{' '}
                                        {t('macros.carbsShort')}:{' '}
                                        {formatNumber(totals.carbs / servingsNum)}g
                                    </span>
                                </div>
                                {servingsNum > 1 && (
                                    <div className="flex flex-wrap justify-between gap-2 text-gray-500">
                                        <span>
                                            {t('meals.totalMeal', { count: servingsNum })}:
                                        </span>
                                        <span>
                                            {formatNumber(totals.calories)} kcal ·{' '}
                                            {t('macros.proteinShort')}: {formatNumber(totals.protein)}g ·{' '}
                                            {t('macros.fatShort')}: {formatNumber(totals.fats)}g ·{' '}
                                            {t('macros.carbsShort')}: {formatNumber(totals.carbs)}g
                                        </span>
                                    </div>
                                )}
                            </div>
                        )}
                    </div>

                    <div className="flex flex-col gap-2">
                        <div className="flex items-center justify-between gap-2">
                            <label className="text-sm font-bold text-gray-700">
                                {t('meals.recipeLabel')}
                            </label>
                            <span className="text-xs text-gray-400">{t('meals.recipeHint')}</span>
                        </div>

                        {recipeSteps.length === 0 ? (
                            <p className="text-xs text-gray-400 italic py-1">{t('meals.noRecipe')}</p>
                        ) : (
                            <ol className="flex flex-col gap-2">
                                {recipeSteps.map((step, index) => (
                                    <li key={step.key} className="flex items-start gap-2">
                                        <span className="w-6 h-6 mt-1.5 shrink-0 rounded-full bg-emerald-600 text-white text-xs font-bold flex items-center justify-center">
                                            {index + 1}
                                        </span>
                                        <textarea
                                            value={step.text}
                                            onChange={(e) => handleStepChange(step.key, e.target.value)}
                                            placeholder={t('meals.stepPlaceholder', { number: index + 1 })}
                                            rows={2}
                                            maxLength={2000}
                                            className="flex-1 border border-gray-300 p-2 rounded text-sm resize-y focus:outline-none focus:border-emerald-500"
                                        />
                                        <div className="flex flex-col gap-0.5 shrink-0">
                                            <button
                                                type="button"
                                                onClick={() => handleMoveStep(index, -1)}
                                                disabled={index === 0}
                                                title={t('meals.moveStepUp')}
                                                aria-label={t('meals.moveStepUp')}
                                                className="text-xs px-1.5 py-0.5 rounded border border-gray-300 text-gray-600 hover:border-emerald-400 disabled:opacity-30 cursor-pointer disabled:cursor-default"
                                            >
                                                ↑
                                            </button>
                                            <button
                                                type="button"
                                                onClick={() => handleMoveStep(index, 1)}
                                                disabled={index === recipeSteps.length - 1}
                                                title={t('meals.moveStepDown')}
                                                aria-label={t('meals.moveStepDown')}
                                                className="text-xs px-1.5 py-0.5 rounded border border-gray-300 text-gray-600 hover:border-emerald-400 disabled:opacity-30 cursor-pointer disabled:cursor-default"
                                            >
                                                ↓
                                            </button>
                                        </div>
                                        <button
                                            type="button"
                                            onClick={() => handleRemoveStep(step.key)}
                                            title={t('meals.removeStep')}
                                            aria-label={t('meals.removeStep')}
                                            className="text-gray-400 hover:text-red-600 text-xl leading-none px-1 mt-1 cursor-pointer"
                                        >
                                            ×
                                        </button>
                                    </li>
                                ))}
                            </ol>
                        )}

                        {recipeSteps.length < MAX_RECIPE_STEPS && (
                            <button
                                type="button"
                                onClick={handleAddStep}
                                className="self-start text-sm text-emerald-700 font-semibold hover:underline cursor-pointer"
                            >
                                + {t('meals.addStep')}
                            </button>
                        )}
                    </div>

                    <TagSelector
                        selectedTagIds={selectedTagIds}
                        onChange={setSelectedTagIds}
                        label={t('meals.tagsLabel')}
                        allowCreate
                    />

                    <div className="flex justify-end gap-3 pt-2 border-t border-gray-200">
                        <button
                            type="button"
                            onClick={onClose}
                            className="bg-gray-200 text-gray-700 text-sm font-semibold px-4 py-2 rounded hover:bg-gray-300 transition cursor-pointer"
                        >
                            {t('common.cancel')}
                        </button>
                        <button
                            type="submit"
                            disabled={saving}
                            className="bg-emerald-600 text-white text-sm font-bold px-5 py-2 rounded hover:bg-emerald-700 transition disabled:opacity-60 cursor-pointer"
                        >
                            {saving ? t('common.saving') : t('common.save')}
                        </button>
                    </div>
                </form>

                {/* Kept outside the meal form so its submit does not also submit the meal */}
                {showNewIngredientModal && (
                    <IngredientFormModal
                        onClose={() => setShowNewIngredientModal(false)}
                        onSaved={(created: Ingredient) => {
                            // Add the new ingredient to the catalog and straight into the meal
                            setAvailableIngredients((prev) => [
                                created,
                                ...prev.filter((ing) => ing.id !== created.id),
                            ]);
                            setShowNewIngredientModal(false);
                            handleAddIngredient(created);
                        }}
                    />
                )}
            </div>
        </div>
    );
}