import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import axios from 'axios';
import axiosClient from '../api/axiosClient';
import type { Ingredient, IngredientPayload } from '../types/ingredient';
import BilingualNameFields from './BilingualNameFields';
import { initialNameFields, toNamePayload, type NameFieldValues } from '../utils/bilingualName';

/** Properties of the ingredient form. */
interface IngredientFormModalProps {
    /** Ingredient to edit; not given when a new one is added. */
    ingredient?: Ingredient | null;
    /** Closes the form without saving. */
    onClose: () => void;
    /** Called with the saved ingredient. */
    onSaved: (saved: Ingredient) => void;
}

/** CSS classes shared by the form fields. */
const INPUT_CLASS =
    'w-full border border-gray-300 p-2 rounded-lg text-sm focus:outline-none focus:border-emerald-500';

/**
 * Converts a number to the text shown in a form field.
 *
 * @param value - the number, or an empty value
 * @returns the number as text, or empty text when there is no value
 */
function toInputValue(value: number | null | undefined): string {
    return value === null || value === undefined ? '' : String(value);
}

/**
 * Reads a nutrition value from a form field. An empty field counts as 0, and a comma can be used as the decimal
 * separator.
 *
 * @param value - the typed text
 * @returns the number, or null when the text is invalid or negative
 */
function parseMacro(value: string): number | null {
    const trimmed = value.trim().replace(',', '.');
    if (trimmed === '') return 0;
    const parsed = Number(trimmed);
    if (Number.isNaN(parsed) || parsed < 0) return null;
    return parsed;
}

/**
 * Reads an optional number from a form field.
 *
 * @param value - the typed text
 * @returns the number, null when the field is empty, or `INVALID` when the text is not a number or is negative
 */
function parseOptionalNumber(value: string): number | null | 'INVALID' {
    const trimmed = value.trim().replace(',', '.');
    if (trimmed === '') return null;
    const parsed = Number(trimmed);
    if (Number.isNaN(parsed) || parsed < 0) return 'INVALID';
    return parsed;
}

/**
 * Reads an optional number greater than zero from a form field.
 *
 * @param value - the typed text
 * @returns the number, null when the field is empty, or `INVALID` when the text is not a positive number
 */
function parseOptionalPositiveNumber(value: string): number | null | 'INVALID' {
    const trimmed = value.trim().replace(',', '.');
    if (trimmed === '') return null;
    const parsed = Number(trimmed);
    if (Number.isNaN(parsed) || parsed <= 0) return 'INVALID';
    return parsed;
}

/**
 * Window with the form for adding or editing an ingredient. It contains the names, brand, barcode, nutrition
 * values per 100 g and the optional weights of a package, serving and piece. Vitamins are optional and stay
 * folded until the user opens them.
 */
export default function IngredientFormModal({
                                                ingredient,
                                                onClose,
                                                onSaved,
                                            }: IngredientFormModalProps) {
    const { t, i18n } = useTranslation();
    const isEn = i18n.language.startsWith('en');
    /** True when an existing ingredient is being edited. */
    const isEdit = Boolean(ingredient);

    /** True when the edited ingredient already has any vitamin values. */
    const hasInitialVitamins = Boolean(
        ingredient &&
        (ingredient.vitaminA100g != null ||
            ingredient.vitaminC100g != null ||
            ingredient.vitaminD100g != null ||
            ingredient.vitaminE100g != null ||
            ingredient.vitaminB12100g != null)
    );

    /** Polish and English name typed in the form. */
    const [names, setNames] = useState<NameFieldValues>(() =>
        initialNameFields(ingredient?.name, ingredient?.nameEn, isEn)
    );
    const [brand, setBrand] = useState(ingredient?.brand ?? '');
    const [barcode, setBarcode] = useState(ingredient?.barcode ?? '');
    const [calories100g, setCalories100g] = useState(toInputValue(ingredient?.calories100g));
    const [protein100g, setProtein100g] = useState(toInputValue(ingredient?.protein100g));
    const [fats100g, setFats100g] = useState(toInputValue(ingredient?.fats100g));
    const [carbs100g, setCarbs100g] = useState(toInputValue(ingredient?.carbs100g));

    const [packageWeightG, setPackageWeightG] = useState(
        toInputValue(ingredient?.packageWeightG)
    );
    const [servingWeightG, setServingWeightG] = useState(
        toInputValue(ingredient?.servingWeightG)
    );
    const [pieceWeightG, setPieceWeightG] = useState(
        toInputValue(ingredient?.pieceWeightG)
    );

    /** True when the vitamin section is unfolded. */
    const [showVitamins, setShowVitamins] = useState(hasInitialVitamins);
    const [vitaminA100g, setVitaminA100g] = useState(toInputValue(ingredient?.vitaminA100g));
    const [vitaminC100g, setVitaminC100g] = useState(toInputValue(ingredient?.vitaminC100g));
    const [vitaminD100g, setVitaminD100g] = useState(toInputValue(ingredient?.vitaminD100g));
    const [vitaminE100g, setVitaminE100g] = useState(toInputValue(ingredient?.vitaminE100g));
    const [vitaminB12100g, setVitaminB12100g] = useState(toInputValue(ingredient?.vitaminB12100g));

    const [error, setError] = useState('');
    const [saving, setSaving] = useState(false);

    /** Validates the form and saves the ingredient. */
    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');

        const namePayload = toNamePayload(names);
        if (!namePayload) {
            setError(t('ingredients.errorNameRequired'));
            return;
        }

        const calories = parseMacro(calories100g);
        const protein = parseMacro(protein100g);
        const fats = parseMacro(fats100g);
        const carbs = parseMacro(carbs100g);

        if (calories === null || protein === null || fats === null || carbs === null) {
            setError(t('ingredients.errorNegativeValues'));
            return;
        }

        const pkgWeight = parseOptionalPositiveNumber(packageWeightG);
        const srvWeight = parseOptionalPositiveNumber(servingWeightG);
        const pcWeight = parseOptionalPositiveNumber(pieceWeightG);

        if (pkgWeight === 'INVALID' || srvWeight === 'INVALID' || pcWeight === 'INVALID') {
            setError(t('ingredients.errorPositiveWeight'));
            return;
        }

        const vitA = parseOptionalNumber(vitaminA100g);
        const vitC = parseOptionalNumber(vitaminC100g);
        const vitD = parseOptionalNumber(vitaminD100g);
        const vitE = parseOptionalNumber(vitaminE100g);
        const vitB12 = parseOptionalNumber(vitaminB12100g);

        if (
            vitA === 'INVALID' ||
            vitC === 'INVALID' ||
            vitD === 'INVALID' ||
            vitE === 'INVALID' ||
            vitB12 === 'INVALID'
        ) {
            setError(t('ingredients.errorNegativeValues'));
            return;
        }

        const payload: IngredientPayload = {
            name: namePayload.name,
            nameEn: namePayload.nameEn,
            brand: brand.trim() || null,
            barcode: barcode.trim() || null,
            calories100g: calories,
            protein100g: protein,
            fats100g: fats,
            carbs100g: carbs,
            vitaminA100g: vitA,
            vitaminC100g: vitC,
            vitaminD100g: vitD,
            vitaminE100g: vitE,
            vitaminB12100g: vitB12,
            packageWeightG: pkgWeight,
            servingWeightG: srvWeight,
            pieceWeightG: pcWeight,
        };

        setSaving(true);
        try {
            const response =
                isEdit && ingredient
                    ? await axiosClient.put<Ingredient>(`/ingredients/${ingredient.id}`, payload)
                    : await axiosClient.post<Ingredient>('/ingredients', payload);

            onSaved(response.data);
        } catch (err) {
            if (axios.isAxiosError(err)) {
                if (err.response?.status === 403) {
                    setError(t('ingredients.editForbidden'));
                } else if (err.response?.status === 409) {
                    setError(t('ingredients.errorDuplicate'));
                } else {
                    setError(isEdit ? t('ingredients.updateError') : t('ingredients.createError'));
                }
            } else {
                setError(isEdit ? t('ingredients.updateError') : t('ingredients.createError'));
            }
        } finally {
            setSaving(false);
        }
    };

    return (
        <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
            <div className="bg-white rounded-xl shadow-xl w-full max-w-lg max-h-[90vh] flex flex-col overflow-hidden">
                <div className="px-5 py-4 border-b border-gray-200 flex items-center justify-between">
                    <h3 className="text-lg font-bold text-gray-800">
                        {isEdit ? t('ingredients.editTitle') : t('ingredients.createTitle')}
                    </h3>
                    <button
                        type="button"
                        onClick={onClose}
                        aria-label={t('common.cancel')}
                        className="text-gray-400 hover:text-gray-700 text-xl leading-none px-2 cursor-pointer"
                    >
                        ×
                    </button>
                </div>

                <form
                    onSubmit={handleSubmit}
                    noValidate
                    className="flex-1 overflow-y-auto px-5 py-4 flex flex-col gap-4"
                >
                    <BilingualNameFields
                        values={names}
                        onChange={setNames}
                        placeholderKey="ingredients.namePlaceholder"
                        maxLength={100}
                        labelClassName="block text-xs font-bold text-gray-600"
                        inputClassName={INPUT_CLASS}
                    />

                    <label className="block">
                        <span className="block text-xs font-bold text-gray-600 mb-1">
                            {t('ingredients.brand')}
                        </span>
                        <input
                            type="text"
                            maxLength={100}
                            value={brand}
                            onChange={(e) => setBrand(e.target.value)}
                            placeholder={t('ingredients.brandPlaceholder')}
                            className={INPUT_CLASS}
                        />
                    </label>

                    <label className="block">
                        <span className="block text-xs font-bold text-gray-600 mb-1">
                            {t('ingredients.barcode')}
                        </span>
                        <input
                            type="text"
                            value={barcode}
                            onChange={(e) => setBarcode(e.target.value)}
                            placeholder={t('ingredients.barcodePlaceholder')}
                            className={INPUT_CLASS}
                        />
                    </label>

                    <div>
                        <span className="block text-xs font-bold text-gray-600 mb-2">
                            {t('ingredients.nutritionPer100g')}
                        </span>
                        <div className="grid grid-cols-2 gap-3">
                            <label className="block">
                                <span className="block text-xs text-gray-500 mb-1">
                                    {t('ingredients.calories')} (kcal)
                                </span>
                                <input
                                    type="number"
                                    min="0"
                                    step="any"
                                    value={calories100g}
                                    onChange={(e) => setCalories100g(e.target.value)}
                                    placeholder="0"
                                    className={INPUT_CLASS}
                                />
                            </label>
                            <label className="block">
                                <span className="block text-xs text-gray-500 mb-1">
                                    {t('ingredients.protein')} (g)
                                </span>
                                <input
                                    type="number"
                                    min="0"
                                    step="any"
                                    value={protein100g}
                                    onChange={(e) => setProtein100g(e.target.value)}
                                    placeholder="0"
                                    className={INPUT_CLASS}
                                />
                            </label>
                            <label className="block">
                                <span className="block text-xs text-gray-500 mb-1">
                                    {t('ingredients.fats')} (g)
                                </span>
                                <input
                                    type="number"
                                    min="0"
                                    step="any"
                                    value={fats100g}
                                    onChange={(e) => setFats100g(e.target.value)}
                                    placeholder="0"
                                    className={INPUT_CLASS}
                                />
                            </label>
                            <label className="block">
                                <span className="block text-xs text-gray-500 mb-1">
                                    {t('ingredients.carbs')} (g)
                                </span>
                                <input
                                    type="number"
                                    min="0"
                                    step="any"
                                    value={carbs100g}
                                    onChange={(e) => setCarbs100g(e.target.value)}
                                    placeholder="0"
                                    className={INPUT_CLASS}
                                />
                            </label>
                        </div>
                    </div>

                    <div className="border-t border-gray-100 pt-3">
                        <span className="block text-xs font-bold text-gray-600 mb-2.5">
                            {t('ingredients.weightsSection')}
                        </span>
                        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                            <label className="block">
                                <span className="block text-xs text-gray-500 mb-1">
                                    {t('ingredients.packageWeight')} (g)
                                </span>
                                <input
                                    type="number"
                                    min="0.01"
                                    step="any"
                                    value={packageWeightG}
                                    onChange={(e) => setPackageWeightG(e.target.value)}
                                    placeholder="np. 150"
                                    className={INPUT_CLASS}
                                />
                            </label>
                            <label className="block">
                                <span className="block text-xs text-gray-500 mb-1">
                                    {t('ingredients.servingWeight')} (g)
                                </span>
                                <input
                                    type="number"
                                    min="0.01"
                                    step="any"
                                    value={servingWeightG}
                                    onChange={(e) => setServingWeightG(e.target.value)}
                                    placeholder="np. 50"
                                    className={INPUT_CLASS}
                                />
                            </label>
                            <label className="block">
                                <span className="block text-xs text-gray-500 mb-1">
                                    {t('ingredients.pieceWeight')} (g)
                                </span>
                                <input
                                    type="number"
                                    min="0.01"
                                    step="any"
                                    value={pieceWeightG}
                                    onChange={(e) => setPieceWeightG(e.target.value)}
                                    placeholder="np. 60"
                                    className={INPUT_CLASS}
                                />
                            </label>
                        </div>
                    </div>

                    <div className="border-t border-gray-100 pt-3">
                        <button
                            type="button"
                            onClick={() => setShowVitamins((prev) => !prev)}
                            className="text-xs font-semibold text-emerald-700 hover:underline cursor-pointer"
                        >
                            {showVitamins
                                ? t('ingredients.hideVitamins')
                                : t('ingredients.showVitamins')}
                        </button>

                        {showVitamins && (
                            <div className="grid grid-cols-2 sm:grid-cols-3 gap-3 mt-3">
                                <label className="block">
                                    <span className="block text-xs text-gray-500 mb-1">
                                        {t('ingredients.vitaminA')} (µg)
                                    </span>
                                    <input
                                        type="number"
                                        min="0"
                                        step="any"
                                        value={vitaminA100g}
                                        onChange={(e) => setVitaminA100g(e.target.value)}
                                        className={INPUT_CLASS}
                                    />
                                </label>
                                <label className="block">
                                    <span className="block text-xs text-gray-500 mb-1">
                                        {t('ingredients.vitaminC')} (mg)
                                    </span>
                                    <input
                                        type="number"
                                        min="0"
                                        step="any"
                                        value={vitaminC100g}
                                        onChange={(e) => setVitaminC100g(e.target.value)}
                                        className={INPUT_CLASS}
                                    />
                                </label>
                                <label className="block">
                                    <span className="block text-xs text-gray-500 mb-1">
                                        {t('ingredients.vitaminD')} (µg)
                                    </span>
                                    <input
                                        type="number"
                                        min="0"
                                        step="any"
                                        value={vitaminD100g}
                                        onChange={(e) => setVitaminD100g(e.target.value)}
                                        className={INPUT_CLASS}
                                    />
                                </label>
                                <label className="block">
                                    <span className="block text-xs text-gray-500 mb-1">
                                        {t('ingredients.vitaminE')} (mg)
                                    </span>
                                    <input
                                        type="number"
                                        min="0"
                                        step="any"
                                        value={vitaminE100g}
                                        onChange={(e) => setVitaminE100g(e.target.value)}
                                        className={INPUT_CLASS}
                                    />
                                </label>
                                <label className="block">
                                    <span className="block text-xs text-gray-500 mb-1">
                                        {t('ingredients.vitaminB12')} (µg)
                                    </span>
                                    <input
                                        type="number"
                                        min="0"
                                        step="any"
                                        value={vitaminB12100g}
                                        onChange={(e) => setVitaminB12100g(e.target.value)}
                                        className={INPUT_CLASS}
                                    />
                                </label>
                            </div>
                        )}
                    </div>

                    {error && <p className="text-red-500 text-sm">{error}</p>}

                    <div className="flex justify-end gap-2 pt-2 border-t border-gray-100">
                        <button
                            type="button"
                            onClick={onClose}
                            className="px-4 py-2 rounded-lg text-sm font-medium text-gray-700 bg-gray-200 hover:bg-gray-300 transition cursor-pointer"
                        >
                            {t('common.cancel')}
                        </button>
                        <button
                            type="submit"
                            disabled={saving}
                            className="px-5 py-2 rounded-lg text-sm font-bold text-white bg-emerald-600 hover:bg-emerald-700 transition disabled:opacity-60 cursor-pointer"
                        >
                            {saving ? t('ingredients.saving') : t('common.save')}
                        </button>
                    </div>
                </form>
            </div>
        </div>
    );
}