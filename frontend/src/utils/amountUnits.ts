/**
 * Units offered by the amount picker. Ingredient amounts are always stored in grams and meal
 * amounts in portions, so every other unit is only a way of entering that stored value.
 */
export type AmountUnit = 'g' | 'portion' | 'piece' | 'package';

export interface AmountUnitOption {
    unit: AmountUnit;
    /** How many base units (grams for ingredients, portions for meals) one of this unit holds */
    baseQty: number;
    /** Weight of one unit in grams, shown next to the unit when known */
    gramsPerUnit: number | null;
}

export interface AmountSelection {
    unit: AmountUnit;
    amount: number;
    /** The chosen amount converted to the base unit (grams or portions) */
    baseQty: number;
}

export interface UnitWeights {
    packageWeightG?: number | null;
    servingWeightG?: number | null;
    pieceWeightG?: number | null;
}

const isPositive = (value: number | null | undefined): value is number =>
    typeof value === 'number' && Number.isFinite(value) && value > 0;

export function round1(value: number): number {
    return Math.round(value * 10) / 10;
}

export function round2(value: number): number {
    return Math.round(value * 100) / 100;
}

/** Parses a user-typed amount, accepting both "1.5" and "1,5". Returns 0 when invalid. */
export function parseAmount(raw: string): number {
    const parsed = Number(raw.trim().replace(',', '.'));
    return Number.isFinite(parsed) && parsed > 0 ? parsed : 0;
}

/** Units for an ingredient: grams plus every household measure that has a known weight. */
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

/** Units for a meal: portions, plus grams when the weight of one portion is known. */
export function mealUnitOptions(portionWeightG: number | null): AmountUnitOption[] {
    const options: AmountUnitOption[] = [
        { unit: 'portion', baseQty: 1, gramsPerUnit: isPositive(portionWeightG) ? portionWeightG : null },
    ];
    if (isPositive(portionWeightG)) {
        options.push({ unit: 'g', baseQty: 1 / portionWeightG, gramsPerUnit: 1 });
    }
    return options;
}

/** Weight of one portion of a meal: all ingredient weights divided by the number of portions. */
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

/** Starting unit for a newly picked ingredient: a piece, a portion or a package before grams. */
export function defaultIngredientSelection(options: AmountUnitOption[]): { unit: AmountUnit; amount: number } {
    for (const unit of ['piece', 'portion', 'package'] as AmountUnit[]) {
        if (options.some((o) => o.unit === unit)) return { unit, amount: 1 };
    }
    return { unit: 'g', amount: 100 };
}

/** Converts a base quantity (grams or portions) into the amount of the given unit. */
export function toUnitAmount(baseQty: number, option: AmountUnitOption): number {
    if (option.baseQty <= 0) return baseQty;
    const value = baseQty / option.baseQty;
    return option.unit === 'g' ? round1(value) : round2(value);
}

/**
 * Picks the unit that best describes a stored amount when it is opened again:
 * a household measure when the amount is a whole or half number of it, otherwise the base unit.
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

/** i18n key of a short unit label */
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