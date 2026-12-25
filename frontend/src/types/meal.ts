import type { Ingredient } from './ingredient';
import type { Tag } from '../components/TagSelector';

/** Ingredient of a meal with its weight. */
export interface MealIngredient {
    /** Unique identifier of the row in the recipe. */
    id: string;
    /** Ingredient with its nutrition values. */
    ingredient: Ingredient;
    /** Weight in grams used in the whole meal. */
    weightG: number;
}

/**
 * Meal from the database with its full recipe. The ingredient weights refer to the whole meal, which gives the
 * default number of portions.
 */
export interface Meal {
    /** Unique identifier of the meal. */
    id: string;
    /** Id of the owner of the meal. */
    userId: string;
    /** Main name of the meal. */
    name: string;
    /** English name of the meal. */
    nameEn: string | null;
    /** Number of portions the recipe gives. */
    defaultServings: number;
    /** True when the meal is shared with all users. */
    isPublic: boolean;
    /** True when the current user marked the meal as a favourite. */
    isFavorite: boolean;
    /** Id of the meal this one was copied from, or null when it is not a variant. */
    parentMealId: string | null;
    /** Id of the main ingredient, used by the generator to avoid repetition. */
    leadingIngredientId: string | null;
    /** Main name of the main ingredient. */
    leadingIngredientName: string | null;
    /** English name of the main ingredient. */
    leadingIngredientNameEn: string | null;
    /** Date and time when the meal was created. */
    createdAt: string;
    /** Ingredients with their weights. */
    ingredients: MealIngredient[];
    /** Tags assigned to the meal. */
    tags: Tag[];
    /** Preparation steps in order. */
    recipeSteps: string[];
}

/** Ingredient sent when a meal is saved. */
export interface MealIngredientRequest {
    /** Id of the ingredient. */
    ingredientId: string;
    /** Weight in grams used in the whole meal. */
    weightG: number;
}

/** Data sent when a meal is added or edited. */
export interface MealRequest {
    /** Main name of the meal. */
    name: string;
    /** English name of the meal. */
    nameEn: string | null;
    /** Number of portions the recipe gives. */
    defaultServings: number;
    /** Id of the meal this one is a variant of, or null. */
    parentMealId: string | null;
    /** Id of the main ingredient, or null when it is not chosen. */
    leadingIngredientId: string | null;
    /** Ingredients with their weights. */
    ingredients: MealIngredientRequest[];
    /** Ids of the assigned tags. */
    tagIds: string[];
    /** Preparation steps in order. */
    recipeSteps: string[];
}