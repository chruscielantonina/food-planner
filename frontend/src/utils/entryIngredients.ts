import type { EntryIngredient } from '../types/calendar';

/** Amounts closer than this (grams for one serving) are treated as equal */
const GRAMS_TOLERANCE = 0.05;

export interface EntryNutrition {
    calories: number;
    protein: number;
    fat: number;
    carbs: number;
    grams: number;
}

/** What the update of a scheduled meal sends about its ingredients */
export interface EntryIngredientsPayload {
    ingredients?: { ingredientId: string; gramsPerServing: number }[];
    resetIngredients?: boolean;
}

/** True when both lists have the same ingredients in the same amounts (order does not matter). */
export function sameIngredients(a: EntryIngredient[], b: EntryIngredient[]): boolean {
    if (a.length !== b.length) return false;
    const grams = new Map(b.map((item) => [item.ingredientId, item.gramsPerServing]));
    return a.every((item) => {
        const other = grams.get(item.ingredientId);
        return other !== undefined && Math.abs(other - item.gramsPerServing) <= GRAMS_TOLERANCE;
    });
}

/** Nutrition and weight of the given number of servings made of these ingredients. */
export function entryNutrition(items: EntryIngredient[], servings: number): EntryNutrition {
    return items.reduce<EntryNutrition>(
        (acc, item) => {
            const grams = item.gramsPerServing * servings;
            const factor = grams / 100;
            return {
                calories: acc.calories + item.calories100g * factor,
                protein: acc.protein + item.protein100g * factor,
                fat: acc.fat + item.fats100g * factor,
                carbs: acc.carbs + item.carbs100g * factor,
                grams: acc.grams + grams,
            };
        },
        { calories: 0, protein: 0, fat: 0, carbs: 0, grams: 0 }
    );
}

/**
 * Builds the ingredient part of an entry update: nothing when the list did not change,
 * a reset when it is back to the recipe, otherwise the whole list.
 */
export function entryIngredientsPayload(
    items: EntryIngredient[],
    original: EntryIngredient[],
    recipe: EntryIngredient[]
): EntryIngredientsPayload {
    if (sameIngredients(items, original)) return {};
    if (sameIngredients(items, recipe)) return { resetIngredients: true };
    return {
        ingredients: items.map((item) => ({
            ingredientId: item.ingredientId,
            gramsPerServing: Math.round(item.gramsPerServing * 1000) / 1000,
        })),
    };
}
