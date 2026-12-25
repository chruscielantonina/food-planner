import type { EntryIngredient, ScheduledMealIngredients } from '../types/calendar';
import type { Meal } from '../types/meal';

/** Largest difference, in grams per serving, at which two amounts are treated as equal. */
const GRAMS_TOLERANCE = 0.05;

/** Calories, macronutrients and weight of a meal entry. */
export interface EntryNutrition {
    /** Energy in kcal. */
    calories: number;
    /** Protein in grams. */
    protein: number;
    /** Fat in grams. */
    fat: number;
    /** Carbohydrates in grams. */
    carbs: number;
    /** Total weight in grams. */
    grams: number;
}

/**
 * Part of a request that describes the ingredients of a meal entry. It is empty when the ingredients were not
 * changed.
 */
export interface EntryIngredientsPayload {
    /** Complete new list of ingredients with amounts for one serving. */
    ingredients?: { ingredientId: string; gramsPerServing: number }[];
    /** True when the entry should use the ingredients from the recipe again. */
    resetIngredients?: boolean;
}

/**
 * Checks if two lists have the same ingredients in the same amounts. The order does not matter.
 *
 * @param a - the first list
 * @param b - the second list
 * @returns true when the lists are equal
 */
export function sameIngredients(a: EntryIngredient[], b: EntryIngredient[]): boolean {
    if (a.length !== b.length) return false;
    const grams = new Map(b.map((item) => [item.ingredientId, item.gramsPerServing]));
    return a.every((item) => {
        const other = grams.get(item.ingredientId);
        return other !== undefined && Math.abs(other - item.gramsPerServing) <= GRAMS_TOLERANCE;
    });
}

/**
 * Calculates the nutrition and weight of a meal entry.
 *
 * @param items - the ingredients with amounts for one serving
 * @param servings - the number of servings
 * @returns the totals for all servings
 */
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
 * Prepares the ingredient part of a request. It is empty when nothing changed, contains a reset when the list
 * is the same as in the recipe, and otherwise contains the whole list.
 *
 * @param items - the current ingredients
 * @param original - the ingredients before editing
 * @param recipe - the ingredients from the recipe
 * @returns the data to send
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

/**
 * Converts the recipe of a meal to amounts for one serving. Ingredients without a weight are skipped.
 *
 * @param meal - the meal with its ingredients
 * @returns the ingredients of one serving
 */
export function recipeFromMeal(meal: Pick<Meal, 'defaultServings' | 'ingredients'>): EntryIngredient[] {
    const servings = Math.max(1, meal.defaultServings || 1);
    return (meal.ingredients ?? [])
        .filter((mi) => mi.ingredient && mi.weightG > 0)
        .map((mi) => ({
            ingredientId: mi.ingredient.id,
            name: mi.ingredient.name,
            nameEn: mi.ingredient.nameEn,
            gramsPerServing: mi.weightG / servings,
            calories100g: mi.ingredient.calories100g ?? 0,
            protein100g: mi.ingredient.protein100g ?? 0,
            fats100g: mi.ingredient.fats100g ?? 0,
            carbs100g: mi.ingredient.carbs100g ?? 0,
            pieceWeightG: mi.ingredient.pieceWeightG ?? null,
        }));
}

/**
 * Prepares the ingredients of a meal that is being added, so they can be changed before saving.
 *
 * @param meal - the chosen meal
 * @returns the data in the same form as for a saved entry
 */
export function draftIngredientsData(
    meal: Pick<Meal, 'defaultServings' | 'ingredients' | 'recipeSteps'>
): ScheduledMealIngredients {
    const recipe = recipeFromMeal(meal);
    return {
        scheduledMealId: '',
        servings: 1,
        ingredientsChanged: false,
        editable: true,
        ingredients: recipe,
        recipe,
        recipeSteps: meal.recipeSteps ?? [],
    };
}

/**
 * Estimates the number of pieces in an amount given in grams, rounded to halves.
 *
 * @param grams - the amount in grams
 * @param pieceWeightG - the weight of one piece in grams
 * @returns the number of pieces, or null when the weight is not known or the result is outside the range from
 * 0.5 to 20
 */
export function approxPieces(grams: number, pieceWeightG: number | null | undefined): number | null {
    if (!pieceWeightG || pieceWeightG <= 0 || grams <= 0) return null;
    const pieces = Math.round((grams / pieceWeightG) * 2) / 2;
    return pieces >= 0.5 && pieces <= 20 ? pieces : null;
}

/**
 * Formats a number with halves, e.g. 0.5 as `½` and 1.5 as `1½`.
 *
 * @param value - the number rounded to halves
 * @returns the text to display
 */
export function formatHalves(value: number): string {
    const whole = Math.floor(value);
    if (value - whole < 0.25) return String(whole);
    return whole > 0 ? `${whole}½` : '½';
}

/**
 * Formats an amount in grams. Amounts from 10 g are shown as whole numbers and smaller ones with up to one
 * decimal place.
 *
 * @param value - the amount in grams
 * @returns the text to display, without the unit
 */
export function formatGrams(value: number): string {
    return value >= 10 ? String(Math.round(value)) : String(Math.round(value * 10) / 10);
}