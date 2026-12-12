import type { Ingredient } from './ingredient';
import type { Tag } from '../components/TagSelector';

export interface MealIngredient {
    id: string;
    ingredient: Ingredient;
    weightG: number;
}

export interface Meal {
    id: string;
    userId: string;
    name: string;
    nameEn: string | null;
    defaultServings: number;
    isPublic: boolean;
    isFavorite: boolean;
    parentMealId: string | null;
    leadingIngredientId: string | null;
    leadingIngredientName: string | null;
    leadingIngredientNameEn: string | null;
    createdAt: string;
    ingredients: MealIngredient[];
    tags: Tag[];
    recipeSteps: string[];
}

export interface MealIngredientRequest {
    ingredientId: string;
    weightG: number;
}

export interface MealRequest {
    name: string;
    nameEn: string | null;
    defaultServings: number;
    parentMealId: string | null;
    leadingIngredientId: string | null;
    ingredients: MealIngredientRequest[];
    tagIds: string[];
    recipeSteps: string[];
}