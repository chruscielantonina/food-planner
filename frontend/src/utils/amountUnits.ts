/**
 * Unit offered by the amount picker. Ingredient amounts are always stored in grams and meal amounts in
 * portions, so every other unit is only a way of entering the stored value.
 */
export type AmountUnit = 'g' | 'portion' | 'piece' | 'package';

/**
 * Unit that can be chosen in the amount picker, with the data needed to convert it to the base unit. The base
 * unit is a gram for ingredients and a portion for meals.
 */
export interface AmountUnitOption {
    /** Unit shown in the picker. */
    unit: AmountUnit;
    /** Number of base units (grams or portions) in one of this unit. */
    baseQty: number;
    /** Weight of one unit in grams, or null when it is not known. */
    gramsPerUnit: number | null;
}

/**
 * Amount chosen in the picker. It keeps both the value entered by the user and the value converted to the base
 * unit.
 */
export interface AmountSelection {
    /** Chosen unit. */
    unit: AmountUnit;
    /** Amount in the chosen unit. */
    amount: number;
    /** Amount converted to the base unit (grams or portions). */
    baseQty: number;
}

/**
 * Weights of the household measures of an ingredient. A measure without a weight is not offered in the picker.
 */
export interface UnitWeights {
    /** Weight of one package in grams. */
    packageWeightG?: number | null;
    /** Weight of one portion in grams. */
    servingWeightG?: number | null;
    /** Weight of one piece in grams. */
    pieceWeightG?: number | null;
}

/** Checks if a value is a finite number greater than 0. */
const isPositive = (value: number | null | undefined): value is number =>
    typeof value === 'number' && Number.isFinite(value) && value > 0;

/**
 * Rounds a number to one decimal place.
 *
 * @param value - the number to round
 * @returns the rounded number
 */
export function round1(value: number): number {
    return Math.round(value * 10) / 10;
}

/**
 * Rounds a number to two decimal places.
 *
 * @param value - the number to round
 * @returns the rounded number
 */
export function round2(value: number): number {
    return Math.round(value * 100) / 100;
}

/**
 * Reads an amount typed by the user. Both `1.5` and `1,5` are accepted.
 *
 * @param raw - the typed text
 * @returns the amount, or 0 when the text is not a positive number
 */
export function parseAmount(raw: string): number {
    const parsed = Number(raw.trim().replace(',', '.'));
    return Number.isFinite(parsed) && parsed > 0 ? parsed : 0;
}

/**
 * Lists the units of an ingredient: grams and every household measure with a known weight.
 *
 * @param weights - the weights of the household measures
 * @returns the available units, with grams first
 */
export function ingredientUnitOptions(weights: UnitWeights): AmountUnitOption[] {
    const options: AmountUnitOption[] = [{ unit: 'g', baseQty: 1, gramsPerUnit: 1 }];
    if (isPositive(weights.pieceWeightG)) {
        options.push({ unit: 'piece', baseQty: weights.pieceWeightG, gramsPerUnit: weights.pieceWeightG });
    }
    if (isPositive(weights.servingWeightG)) {
        options.push({ unit: 'portion', baseQty: weights.servingWeightG, gramsPerUnit: weights.servingWeightG });
    }
    if (isPositive(weights.packageWeightG)) {
        options.push({ unit: 'package', baseQty: weights.packageWeightG, gramsPerUnit: weights.packageWeightG });
    }
    return options;
}

/**
 * Lists the units of a meal: portions, and also grams when the weight of one portion is known.
 *
 * @param portionWeightG - the weight of one portion in grams, or null when it is not known
 * @returns the available units, with portions first
 */
export function mealUnitOptions(portionWeightG: number | null): AmountUnitOption[] {
    const options: AmountUnitOption[] = [
        { unit: 'portion', baseQty: 1, gramsPerUnit: isPositive(portionWeightG) ? portionWeightG : null },
    ];
    if (isPositive(portionWeightG)) {
        options.push({ unit: 'g', baseQty: 1 / portionWeightG, gramsPerUnit: 1 });
    }
    return options;
}

/**
 * Calculates the weight of one portion of a meal by dividing the weight of all ingredients by the number of
 * portions.
 *
 * @param ingredientWeights - the weights of the ingredients in grams
 * @param defaultServings - the number of portions in the recipe
 * @returns the weight in grams, or null when no ingredient has a weight
 */
export function mealPortionWeightG(
    ingredientWeights: (number | null | undefined)[],
    defaultServings: number | null | undefined
): number | null {
    const total = ingredientWeights.reduce<number>(
        (sum, w) => sum + (isPositive(w) ? w : 0),
        0
    );
    if (total <= 0) return null;
    return total / Math.max(1, defaultServings || 1);
}

/**
 * Chooses the starting unit for a newly picked ingredient. A piece, a portion and a package are preferred over
 * grams, in this order.
 *
 * @param options - the units available for the ingredient
 * @returns one household measure, or 100 g when there is none
 */
export function defaultIngredientSelection(options: AmountUnitOption[]): { unit: AmountUnit; amount: number } {
    for (const unit of ['piece', 'portion', 'package'] as AmountUnit[]) {
        if (options.some((o) => o.unit === unit)) return { unit, amount: 1 };
    }
    return { unit: 'g', amount: 100 };
}

/**
 * Converts an amount in the base unit to the given unit.
 *
 * @param baseQty - the amount in grams or portions
 * @param option - the target unit
 * @returns the amount rounded to one decimal place for grams and two for other units
 */
export function toUnitAmount(baseQty: number, option: AmountUnitOption): number {
    if (option.baseQty <= 0) return baseQty;
    const value = baseQty / option.baseQty;
    return option.unit === 'g' ? round1(value) : round2(value);
}

/**
 * Chooses the unit that best describes a stored amount when it is opened again. A household measure is used
 * when the amount is a whole or half number of it, up to 20; otherwise the base unit is used.
 *
 * @param baseQty - the stored amount in grams or portions
 * @param options - the available units, with the base unit first
 * @returns the chosen unit and the amount in this unit
 */
export function bestUnitFor(baseQty: number, options: AmountUnitOption[]): { unit: AmountUnit; amount: number } {
    const base = options[0];
    for (const option of options) {
        if (option === base || option.unit === 'g') continue;
        const amount = baseQty / option.baseQty;
        const doubled = amount * 2;
        if (amount > 0 && amount <= 20 && Math.abs(doubled - Math.round(doubled)) < 0.01) {
            return { unit: option.unit, amount: round2(amount) };
        }
    }
    return { unit: base.unit, amount: toUnitAmount(baseQty, base) };
}

/**
 * Finds the translation key of a short unit label.
 *
 * @param unit - the unit to describe
 * @returns the translation key
 */
export function unitLabelKey(unit: AmountUnit): string {
    switch (unit) {
        case 'portion':
            return 'units.portion';
        case 'piece':
            return 'ingredients.unitPiece';
        case 'package':
            return 'ingredients.unitPackage';
        default:
            return 'units.g';
    }
}