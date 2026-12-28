import type { MealType } from './diary';

/**
 * Group of meals used by the plan generator and recommendations: all available meals, only own, only
 * favourites, or own and favourites together.
 */
export type MealSource = 'ALL' | 'OWN' | 'FAVORITES' | 'OWN_AND_FAVORITES';

/**
 * Entry of the meal schedule, shared by the calendar and the diary. It is either a meal or a single ingredient,
 * and its nutrition values refer to the portions eaten by the user.
 */
export interface ScheduledMealResponse {
    /** Unique identifier of the entry. */
    id: string;
    /** Id of the meal, or null for a single ingredient. */
    mealId: string | null;
    /** Id of the ingredient, or null for a meal. */
    ingredientId: string | null;
    /** Id of the cooked batch, or null when the meal does not come from one. */
    batchId: string | null;
    /** Main name of the meal or ingredient. */
    name: string;
    /** English name of the meal or ingredient. */
    nameEn?: string | null;
    /** Unit of the amount: `portion` for meals, `g` for ingredients. */
    unit: string | null;
    /** Date of the entry in the `YYYY-MM-DD` format. */
    scheduledDate: string;
    /** Optional time of the meal. */
    scheduledTime: string | null;
    /** Meal type the entry belongs to. */
    mealType: MealType;
    /** Number of portions eaten by the user, or grams of a single ingredient. */
    servings: number;
    /** Portions of a cooked batch eaten by other people, not counted in the user's balance. */
    othersServings?: number;
    /** True when the entry is in the diary. The backend sends this value as `eaten`. */
    isEaten?: boolean;
    /** True when the entry is in the diary; read it with `isScheduledMealEaten`. */
    eaten?: boolean;
    /** True for the entry that represents cooking the batch. The backend sends this value as `prepDay`. */
    isPrepDay?: boolean;
    /** True for the entry that represents cooking the batch; read it with `isScheduledMealPrepDay`. */
    prepDay?: boolean;
    /** True for entries added directly in the diary, which the calendar does not show. */
    addedInDiary?: boolean;
    /** True when the ingredients were changed for this entry only. */
    ingredientsChanged?: boolean;
    /** Energy value of the entry in kcal. */
    calories: number;
    /** Protein in grams. */
    protein: number;
    /** Fat in grams. */
    fats: number;
    /** Carbohydrates in grams. */
    carbs: number;
}

/** Data of a new schedule entry. Either a meal or a single ingredient is given. */
export interface ScheduledMealRequest {
    /** Id of the meal. */
    mealId?: string | null;
    /** Id of the single ingredient. */
    ingredientId?: string | null;
    /** Date of the entry in the `YYYY-MM-DD` format. */
    scheduledDate: string;
    /** Optional time of the meal. */
    scheduledTime?: string | null;
    /** Meal type the entry is added to. */
    mealType: MealType;
    /** Number of portions, or grams of a single ingredient. */
    servings: number;
}

/** Changes of a schedule entry. Fields that are not given stay unchanged. */
export interface ScheduledMealUpdateRequest {
    /** Id of the meal that replaces the current one. */
    mealId?: string;
    /** Id of the ingredient that replaces the current one. */
    ingredientId?: string;
    /** New number of portions, or grams of a single ingredient. */
    servings?: number;
    /** True moves the entry to the diary, false moves it back to the calendar. */
    isEaten?: boolean;
    /** New meal type. */
    mealType?: MealType;
    /** New date in the `YYYY-MM-DD` format. */
    scheduledDate?: string;
    /** New time of the meal. */
    scheduledTime?: string | null;
    /** True removes the time. It is needed because an empty `scheduledTime` means no change. */
    clearScheduledTime?: boolean;
}

/** Ingredient of a recommended meal, scaled to the recommended number of portions. */
export interface ScaledIngredientDto {
    /** Id of the ingredient. */
    ingredientId: string;
    /** Main name of the ingredient. */
    ingredientName: string;
    /** English name of the ingredient. */
    ingredientNameEn?: string | null;
    /** Weight in grams for all recommended portions. */
    weightG: number;
}

/**
 * Meal proposed by the plan generator or by single meal recommendations. Besides the nutrition values it
 * contains the points that decided about the choice.
 */
export interface GeneratedMealSlotResponse {
    /** Meal type the meal is proposed for. */
    mealType: MealType;
    /** Id of the proposed meal. */
    mealId: string;
    /** Main name of the meal. */
    mealName: string;
    /** English name of the meal. */
    mealNameEn?: string | null;
    /** Recommended number of portions. */
    servings: number;
    /** Id of the main ingredient, used to avoid repetition. */
    leadingIngredientId: string | null;
    /** Main name of the main ingredient. */
    leadingIngredientName: string | null;
    /** English name of the main ingredient. */
    leadingIngredientNameEn?: string | null;
    /** Energy value of the recommended portions in kcal. */
    calories: number;
    /** Protein in grams. */
    protein: number;
    /** Fat in grams. */
    fats: number;
    /** Carbohydrates in grams. */
    carbs: number;
    /** Sum of the points below, at most 100. */
    totalScore: number;
    /** Points for matching the calorie and macronutrient targets, at most 50. */
    nutritionScore: number;
    /** Points for using products from the pantry, at most 30. */
    pantryScore: number;
    /** Points for a meal that was not planned recently, at most 20. */
    recencyScore: number;
    /** Names of the ingredients fully covered by the pantry. */
    matchedPantryIngredients: string[];
    /** Names of those ingredients that expire within 3 days. */
    expiringSoonIngredients: string[];
    /** Ingredients scaled to the recommended portions. */
    ingredients: ScaledIngredientDto[];
}

/** One day of a generated plan. The meals are only a preview and are not saved in the schedule yet. */
export interface GeneratedDayPlanResponse {
    /** Day in the `YYYY-MM-DD` format. */
    date: string;
    /** Daily calorie target in kcal. */
    targetCalories: number;
    /** Total energy value of the meals in kcal. */
    totalCalories: number;
    /** Total protein in grams. */
    totalProtein: number;
    /** Total fat in grams. */
    totalFats: number;
    /** Total carbohydrates in grams. */
    totalCarbs: number;
    /** Score of the whole day; a higher value means a better match. */
    dayScore: number;
    /** Meals proposed for the day. */
    meals: GeneratedMealSlotResponse[];
}

/** Preview of a generated meal plan, which is not saved until the user approves it. */
export interface GeneratedPlanResponse {
    /** First day of the plan in the `YYYY-MM-DD` format. */
    dateFrom: string;
    /** Last day of the plan in the `YYYY-MM-DD` format. */
    dateTo: string;
    /** Number of days in the plan. */
    totalDays: number;
    /** Meals and totals of each day. */
    days: GeneratedDayPlanResponse[];
    /** Messages about compromises, e.g. a repeated meal. */
    warnings: string[];
}

/** Options of the meal plan generator. */
export interface MealPlanGenerateRequest {
    /** First day of the plan in the `YYYY-MM-DD` format. */
    dateFrom: string;
    /** Last day of the plan in the `YYYY-MM-DD` format. */
    dateTo: string;
    /** Meal types to fill; the preferred ones from the profile when not given. */
    mealTypes?: MealType[];
    /** True when the plan replaces the meals already scheduled; by default only empty slots are filled. */
    overwriteExisting?: boolean;
    /** Group of meals to choose from. */
    mealSource?: MealSource;
    /** True when the portions are adjusted to the calorie target. */
    autoScaleServings?: boolean;
    /** Fixed number of portions, used when they are not adjusted. */
    servingsPerMeal?: number;
    /** True when meals made of products from the pantry are preferred. */
    prioritizePantry?: boolean;
    /** Allowed deviation from the daily calorie target, in percent. */
    calorieTolerancePercent?: number;
}

/** Meals from the plan preview to be saved in the schedule. */
export interface ApplyMealPlanRequest {
    /** True replaces the meals already planned in the same slots, false keeps them. */
    overwriteExisting: boolean;
    /** Meals to save. */
    items: {
        /** Date of the meal in the `YYYY-MM-DD` format. */
        date: string;
        /** Meal type of the slot. */
        mealType: MealType;
        /** Id of the meal. */
        mealId: string;
        /** Number of portions. */
        servings: number;
        /** Optional time of the meal. */
        scheduledTime?: string | null;
    }[];
}

/** Result of saving a generated plan. */
export interface ApplyMealPlanResponse {
    /** Number of saved meals. */
    savedCount: number;
    /** Number of existing entries replaced by the plan. */
    replacedCount: number;
    /** Number of meals skipped because their slot was occupied. */
    skippedCount: number;
}

/** Options of the recommendations for one calendar slot. */
export interface SingleMealRecommendationRequest {
    /** Date of the slot in the `YYYY-MM-DD` format. */
    date: string;
    /** Meal type of the slot. */
    mealType: MealType;
    /** Id of the entry being replaced, which is left out of the day's calories. */
    replaceScheduledMealId?: string | null;
    /** Ids of the meals to skip, e.g. those already shown. */
    excludeMealIds?: string[];
    /** Group of meals to choose from. */
    mealSource?: MealSource;
    /** True when the portions are adjusted to the calorie target. */
    autoScaleServings?: boolean;
    /** Fixed number of portions, used when they are not adjusted. */
    servings?: number;
    /** Calorie target of the meal; calculated automatically when not given. */
    targetCaloriesOverride?: number;
    /** True when meals made of products from the pantry are preferred. */
    prioritizePantry?: boolean;
    /** Maximum number of recommendations. */
    limit?: number;
}

/** Meals recommended for one calendar slot, together with the calorie values they are based on. */
export interface SingleMealRecommendationResponse {
    /** Date of the slot in the `YYYY-MM-DD` format. */
    date: string;
    /** Meal type of the slot. */
    mealType: MealType;
    /** Daily calorie target in kcal. */
    dailyTargetCalories: number;
    /** Calories already planned for the day, without the meal being replaced. */
    alreadyScheduledCalories: number;
    /** Calories left for the day; negative when the target is exceeded. */
    remainingDailyCalories: number;
    /** Calorie target of the recommended meal in kcal. */
    slotTargetCalories: number;
    /** Recommended meals, best match first. */
    recommendations: GeneratedMealSlotResponse[];
    /** Messages about compromises, e.g. a repeated main ingredient. */
    warnings: string[];
}

/**
 * Meal cooked in many portions at once. It contains the number of cooked and remaining portions, the nutrition
 * values of one portion and the entries that use the batch.
 */
export interface MealPrepBatchResponse {
    /** Unique identifier of the batch. */
    id: string;
    /** Id of the cooked meal. */
    mealId: string;
    /** Main name of the meal. */
    mealName: string;
    /** English name of the meal. */
    mealNameEn?: string | null;
    /** Date of cooking in the `YYYY-MM-DD` format. */
    cookedDate: string;
    /** Number of all cooked portions, including those for other people. */
    totalServings: number;
    /** Number of portions not assigned to the schedule yet. */
    remainingServings: number;
    /** Number of assigned portions for other people. */
    othersServings?: number;
    /** Energy value of one portion in kcal. */
    caloriesPerServing: number;
    /** Protein in one portion in grams. */
    proteinPerServing: number;
    /** Fat in one portion in grams. */
    fatsPerServing: number;
    /** Carbohydrates in one portion in grams. */
    carbsPerServing: number;
    /** Schedule entries that use portions of the batch. */
    scheduledMeals: ScheduledMealResponse[];
}

/** Data of a new cooked batch. */
export interface MealPrepRequest {
    /** Id of the meal to cook. */
    mealId: string;
    /** Date of cooking in the `YYYY-MM-DD` format. */
    cookedDate: string;
    /** Number of all portions, including those for other people. */
    totalServings: number;
    /** Slots the portions are assigned to; the first one represents the cooking of the batch. */
    scheduleSlots?: {
        /** Date of the slot in the `YYYY-MM-DD` format. */
        scheduledDate: string;
        /** Optional time of the meal. */
        scheduledTime?: string | null;
        /** Meal type of the slot. */
        mealType: MealType;
        /** Number of portions eaten by the user. */
        servings: number;
        /** Number of portions eaten by other people. */
        othersServings?: number;
    }[];
}

/** Assignment of the remaining portions of a batch to a calendar slot. */
export interface MealPrepAssignRequest {
    /** Date of the slot in the `YYYY-MM-DD` format. */
    scheduledDate: string;
    /** Optional time of the meal. */
    scheduledTime?: string | null;
    /** Meal type of the slot. */
    mealType: MealType;
    /** Number of assigned portions. */
    servings: number;
}

/**
 * Checks if an entry is in the diary, no matter which of the two field names the response uses.
 *
 * @param item - the schedule entry
 * @returns true when the entry was moved to the diary or added there
 */
export function isScheduledMealEaten(item: ScheduledMealResponse): boolean {
    if (typeof item.eaten === 'boolean') return item.eaten;
    if (typeof item.isEaten === 'boolean') return item.isEaten;
    return false;
}

/**
 * Checks if an entry represents cooking the batch, no matter which of the two field names the response uses.
 *
 * @param item - the schedule entry
 * @returns true for the entry of the cooking day
 */
export function isScheduledMealPrepDay(item: ScheduledMealResponse): boolean {
    if (typeof item.prepDay === 'boolean') return item.prepDay;
    if (typeof item.isPrepDay === 'boolean') return item.isPrepDay;
    return false;
}

/** Calories and macronutrients. Depending on the field, the values are amounts or percentages of the target. */
export interface MacroTotals {
    /** Energy value in kcal, or its percentage. */
    calories: number;
    /** Protein in grams, or its percentage. */
    protein: number;
    /** Fat in grams, or its percentage. */
    fats: number;
    /** Carbohydrates in grams, or their percentage. */
    carbs: number;
}


/**
 * Balance of one day. It compares planned and eaten meals with the daily targets and shows how much is left.
 */
export interface DailyBalanceResponse {
    /** Day in the `YYYY-MM-DD` format. */
    date: string;
    /** True when the targets come from the user's profile, false when default ones are used. */
    profileConfigured: boolean;
    /** Daily targets. */
    targets: MacroTotals;
    /** Totals of the planned meals, without food added directly in the diary. */
    planned: MacroTotals;
    /** Totals of the eaten meals. */
    eaten: MacroTotals;
    /** Targets minus the planned meals. */
    remainingToPlan: MacroTotals;
    /** Targets minus the eaten meals; negative when a target is exceeded. */
    remainingToEat: MacroTotals;
    /** Percentage of the targets covered by planned meals. */
    plannedPercent: MacroTotals;
    /** Percentage of the targets covered by eaten meals. */
    eatenPercent: MacroTotals;
    /** All entries of the day. */
    meals: ScheduledMealResponse[];
}

/**
 * Ingredient of a schedule entry, with its amount for one portion. The nutrition values per 100 g let the
 * window recalculate the entry while the user changes the amounts.
 */
export interface EntryIngredient {
    /** Id of the ingredient. */
    ingredientId: string;
    /** Main name of the ingredient. */
    name: string;
    /** English name of the ingredient. */
    nameEn?: string | null;
    /** Weight in grams for one portion. */
    gramsPerServing: number;
    /** Energy value in kcal per 100 g. */
    calories100g: number;
    /** Protein in grams per 100 g. */
    protein100g: number;
    /** Fat in grams per 100 g. */
    fats100g: number;
    /** Carbohydrates in grams per 100 g. */
    carbs100g: number;
    /** Weight of one piece in grams, or null when the ingredient is not counted in pieces. */
    pieceWeightG?: number | null;
}

/**
 * Ingredients used by a schedule entry together with the recipe of its meal, so the changes can be shown and
 * undone.
 */
export interface ScheduledMealIngredients {
    /** Id of the schedule entry. */
    scheduledMealId: string;
    /** Number of portions eaten by the user. */
    servings: number;
    /** True when the ingredients differ from the recipe. */
    ingredientsChanged: boolean;
    /** False for portions of a cooked batch, which keep the recipe they were cooked from. */
    editable: boolean;
    /** Ingredients used by this entry. */
    ingredients: EntryIngredient[];
    /** Ingredients of the original recipe. */
    recipe: EntryIngredient[];
    /** Preparation steps of the meal, in order. */
    recipeSteps?: string[];
}
