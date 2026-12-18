export type MealType =
    | 'BREAKFAST'
    | 'SECOND_BREAKFAST'
    | 'LUNCH'
    | 'SNACK'
    | 'DINNER';

export type EntrySourceType = 'MEAL' | 'INGREDIENT';

export interface DiaryEntry {
    id: string;
    mealType: MealType;
    sourceType: EntrySourceType;
    sourceId: string;
    name: string;
    quantity: number;
    unit: 'g' | 'portion';
    baseQuantity: number;
    baseCalories: number;
    baseProtein: number;
    baseFat: number;
    baseCarbs: number;
    calories: number;
    protein: number;
    fat: number;
    carbs: number;
    /** Meal ingredients changed for this entry only, in grams for one serving */
    ingredients?: { ingredientId: string; gramsPerServing: number }[];
}

export interface CatalogTag {
    id: string;
    name: string;
    nameEn?: string | null;
}

export interface CatalogMeal {
    id: string;
    name: string;
    nameEn?: string | null;
    calories: number;
    protein: number;
    fat: number;
    carbs: number;
    tags: CatalogTag[];
    ingredientIds: string[];
}

export interface CatalogIngredient {
    id: string;
    name: string;
    calories: number;
    protein: number;
    fat: number;
    carbs: number;
    tags: CatalogTag[];
}

export interface UserExclusion {
    id: string;
    userId: string;
    ingredientId: string | null;
    ingredientName: string | null;
    ingredientNameEn?: string | null;
    tagId: string | null;
    tagName: string | null;
    tagNameEn?: string | null;
}

export interface DietProfileSummary {
    targetCalories: number;
    targetProteinG: number;
    targetFatsG: number;
    targetCarbsG: number;
    preferredMealTypes: MealType[];
}
