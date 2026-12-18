import type { MealType } from './diary';

export type MealSource = 'ALL' | 'OWN' | 'FAVORITES' | 'OWN_AND_FAVORITES';

export interface ScheduledMealResponse {
    id: string;
    mealId: string | null;
    ingredientId: string | null;
    batchId: string | null;
    name: string;
    nameEn?: string | null;
    unit: string | null;
    scheduledDate: string;
    scheduledTime: string | null;
    mealType: MealType;
    servings: number;
    /** Servings of a meal prep batch eaten by other people; not counted in the user's balance */
    othersServings?: number;
    isEaten?: boolean;
    eaten?: boolean;
    isPrepDay?: boolean;
    prepDay?: boolean;
    /** True for entries added directly in the diary; the calendar does not show them */
    addedInDiary?: boolean;
    /** True when the meal's ingredients were changed for this entry only */
    ingredientsChanged?: boolean;
    calories: number;
    protein: number;
    fats: number;
    carbs: number;
}

export interface ScheduledMealRequest {
    mealId?: string | null;
    ingredientId?: string | null;
    scheduledDate: string;
    scheduledTime?: string | null;
    mealType: MealType;
    servings: number;
}

export interface ScheduledMealUpdateRequest {
    mealId?: string;
    ingredientId?: string;
    servings?: number;
    isEaten?: boolean;
    mealType?: MealType;
    scheduledDate?: string;
    scheduledTime?: string | null;
    /** Set to true to remove the time (null scheduledTime alone means unchanged) */
    clearScheduledTime?: boolean;
}

export interface ScaledIngredientDto {
    ingredientId: string;
    ingredientName: string;
    ingredientNameEn?: string | null;
    weightG: number;
}

export interface GeneratedMealSlotResponse {
    mealType: MealType;
    mealId: string;
    mealName: string;
    mealNameEn?: string | null;
    servings: number;
    leadingIngredientId: string | null;
    leadingIngredientName: string | null;
    leadingIngredientNameEn?: string | null;
    calories: number;
    protein: number;
    fats: number;
    carbs: number;
    totalScore: number;
    nutritionScore: number;
    pantryScore: number;
    recencyScore: number;
    matchedPantryIngredients: string[];
    expiringSoonIngredients: string[];
    ingredients: ScaledIngredientDto[];
}

export interface GeneratedDayPlanResponse {
    date: string;
    targetCalories: number;
    totalCalories: number;
    totalProtein: number;
    totalFats: number;
    totalCarbs: number;
    dayScore: number;
    meals: GeneratedMealSlotResponse[];
}

export interface GeneratedPlanResponse {
    dateFrom: string;
    dateTo: string;
    totalDays: number;
    days: GeneratedDayPlanResponse[];
    warnings: string[];
}

export interface MealPlanGenerateRequest {
    dateFrom: string;
    dateTo: string;
    mealTypes?: MealType[];
    mealSource?: MealSource;
    autoScaleServings?: boolean;
    servingsPerMeal?: number;
    prioritizePantry?: boolean;
    calorieTolerancePercent?: number;
}

export interface ApplyMealPlanRequest {
    overwriteExisting: boolean;
    items: {
        date: string;
        mealType: MealType;
        mealId: string;
        servings: number;
        scheduledTime?: string | null;
    }[];
}

export interface ApplyMealPlanResponse {
    savedCount: number;
    replacedCount: number;
    skippedCount: number;
}

export interface SingleMealRecommendationRequest {
    date: string;
    mealType: MealType;
    replaceScheduledMealId?: string | null;
    excludeMealIds?: string[];
    mealSource?: MealSource;
    autoScaleServings?: boolean;
    servings?: number;
    targetCaloriesOverride?: number;
    prioritizePantry?: boolean;
    limit?: number;
}

export interface SingleMealRecommendationResponse {
    date: string;
    mealType: MealType;
    dailyTargetCalories: number;
    alreadyScheduledCalories: number;
    remainingDailyCalories: number;
    slotTargetCalories: number;
    recommendations: GeneratedMealSlotResponse[];
    warnings: string[];
}

export interface MealPrepBatchResponse {
    id: string;
    mealId: string;
    mealName: string;
    mealNameEn?: string | null;
    cookedDate: string;
    totalServings: number;
    remainingServings: number;
    othersServings?: number;
    caloriesPerServing: number;
    proteinPerServing: number;
    fatsPerServing: number;
    carbsPerServing: number;
    scheduledMeals: ScheduledMealResponse[];
}

export interface MealPrepRequest {
    mealId: string;
    cookedDate: string;
    totalServings: number;
    scheduleSlots?: {
        scheduledDate: string;
        scheduledTime?: string | null;
        mealType: MealType;
        servings: number;
        othersServings?: number;
    }[];
}

export interface MealPrepAssignRequest {
    scheduledDate: string;
    scheduledTime?: string | null;
    mealType: MealType;
    servings: number;
}

export function isScheduledMealEaten(item: ScheduledMealResponse): boolean {
    if (typeof item.eaten === 'boolean') return item.eaten;
    if (typeof item.isEaten === 'boolean') return item.isEaten;
    return false;
}

export function isScheduledMealPrepDay(item: ScheduledMealResponse): boolean {
    if (typeof item.prepDay === 'boolean') return item.prepDay;
    if (typeof item.isPrepDay === 'boolean') return item.isPrepDay;
    return false;
}

export interface MacroTotals {
    calories: number;
    protein: number;
    fats: number;
    carbs: number;
}


export interface DailyBalanceResponse {
    date: string;
    profileConfigured: boolean;
    targets: MacroTotals;
    planned: MacroTotals;
    eaten: MacroTotals;
    remainingToPlan: MacroTotals;
    remainingToEat: MacroTotals;
    plannedPercent: MacroTotals;
    eatenPercent: MacroTotals;
    meals: ScheduledMealResponse[];
}

/** One ingredient of a scheduled meal, with its amount for one serving */
export interface EntryIngredient {
    ingredientId: string;
    name: string;
    nameEn?: string | null;
    gramsPerServing: number;
    calories100g: number;
    protein100g: number;
    fats100g: number;
    carbs100g: number;
    /** Weight of one piece in grams; null when the ingredient is not counted in pieces */
    pieceWeightG?: number | null;
}

/** Ingredients a scheduled meal uses, together with its meal's recipe */
export interface ScheduledMealIngredients {
    scheduledMealId: string;
    servings: number;
    ingredientsChanged: boolean;
    /** False for meal prep portions, which keep the recipe of the cooked pot */
    editable: boolean;
    ingredients: EntryIngredient[];
    recipe: EntryIngredient[];
    /** Preparation steps of the meal, in order */
    recipeSteps?: string[];
}
