import type { EntryIngredient, ScheduledMealIngredients } from '../types/calendar';
import type { Meal } from '../types/meal';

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

/** Ingredients of one serving of a meal's recipe. */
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

/** Ingredient data for a meal that is about to be added, so it can be changed before saving. */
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
 * Approximate number of pieces in a gram amount, rounded to halves.
 * Null when the ingredient has no piece weight, or the amount is under half a piece or over 20 pieces.
 */
export function approxPieces(grams: number, pieceWeightG: number | null | undefined): number | null {
    if (!pieceWeightG || pieceWeightG <= 0 || grams <= 0) return null;
    const pieces = Math.round((grams / pieceWeightG) * 2) / 2;
    return pieces >= 0.5 && pieces <= 20 ? pieces : null;
}

/** Writes 0.5 as ½ and 1.5 as 1½. */
export function formatHalves(value: number): string {
    const whole = Math.floor(value);
    if (value - whole < 0.25) return String(whole);
    return whole > 0 ? `${whole}½` : '½';
}

/** Gram amounts are shown whole, small ones with one decimal. */
export function formatGrams(value: number): string {
    return value >= 10 ? String(Math.round(value)) : String(Math.round(value * 10) / 10);
}
