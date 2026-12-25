/** Meal type during the day. */
export type MealType =
    | 'BREAKFAST'
    | 'SECOND_BREAKFAST'
    | 'LUNCH'
    | 'SNACK'
    | 'DINNER';

/** Type of a diary entry: a whole meal or a single ingredient. */
export type EntrySourceType = 'MEAL' | 'INGREDIENT';

/**
 * Entry chosen in the window for adding food to the diary. It contains the chosen amount with its nutrition
 * values, and the base values they were calculated from.
 */
export interface DiaryEntry {
    /** Unique identifier of the entry. */
    id: string;
    /** Meal type the entry belongs to. */
    mealType: MealType;
    /** Type of the entry: a meal or an ingredient. */
    sourceType: EntrySourceType;
    /** Id of the meal or ingredient. */
    sourceId: string;
    /** Name in the interface language. */
    name: string;
    /** Chosen amount in the given unit. */
    quantity: number;
    /** Unit of the amount: `portion` for meals, `g` for ingredients. */
    unit: 'g' | 'portion';
    /** Amount the base values refer to: 1 portion or 100 g. */
    baseQuantity: number;
    /** Energy value of the base amount in kcal. */
    baseCalories: number;
    /** Protein in the base amount in grams. */
    baseProtein: number;
    /** Fat in the base amount in grams. */
    baseFat: number;
    /** Carbohydrates in the base amount in grams. */
    baseCarbs: number;
    /** Energy value of the chosen amount in kcal. */
    calories: number;
    /** Protein in the chosen amount in grams. */
    protein: number;
    /** Fat in the chosen amount in grams. */
    fat: number;
    /** Carbohydrates in the chosen amount in grams. */
    carbs: number;
    /** Meal ingredients changed for this entry only, in grams for one portion. */
    ingredients?: { ingredientId: string; gramsPerServing: number }[];
}

/** Tag assigned to a meal or an ingredient. */
export interface CatalogTag {
    /** Unique identifier of the tag. */
    id: string;
    /** Main name of the tag. */
    name: string;
    /** English name of the tag. */
    nameEn?: string | null;
}

/** Meal shown on the list in the add window, with nutrition values of one portion. */
export interface CatalogMeal {
    /** Unique identifier of the meal. */
    id: string;
    /** Main name of the meal. */
    name: string;
    /** English name of the meal. */
    nameEn?: string | null;
    /** Energy value of one portion in kcal. */
    calories: number;
    /** Protein in one portion in grams. */
    protein: number;
    /** Fat in one portion in grams. */
    fat: number;
    /** Carbohydrates in one portion in grams. */
    carbs: number;
    /** Tags of the meal, compared with the user's exclusions. */
    tags: CatalogTag[];
    /** Ids of the ingredients, compared with the user's exclusions. */
    ingredientIds: string[];
}

/** Ingredient shown on the list in the add window, with nutrition values per 100 g. */
export interface CatalogIngredient {
    /** Unique identifier of the ingredient. */
    id: string;
    /** Main name of the ingredient. */
    name: string;
    /** Energy value in kcal per 100 g. */
    calories: number;
    /** Protein in grams per 100 g. */
    protein: number;
    /** Fat in grams per 100 g. */
    fat: number;
    /** Carbohydrates in grams per 100 g. */
    carbs: number;
    /** Tags of the ingredient, compared with the user's exclusions. */
    tags: CatalogTag[];
}

/**
 * Tag or ingredient excluded by the user. Exactly one of the two is set, and the fields of the other one are
 * null.
 */
export interface UserExclusion {
    /** Unique identifier of the exclusion. */
    id: string;
    /** Id of the user who added the exclusion. */
    userId: string;
    /** Id of the excluded ingredient. */
    ingredientId: string | null;
    /** Main name of the excluded ingredient. */
    ingredientName: string | null;
    /** English name of the excluded ingredient. */
    ingredientNameEn?: string | null;
    /** Id of the excluded tag. */
    tagId: string | null;
    /** Main name of the excluded tag. */
    tagName: string | null;
    /** English name of the excluded tag. */
    tagNameEn?: string | null;
}

/**
 * Part of the dietetic profile needed by the diary and the calendar: the daily targets and the preferred meal
 * types.
 */
export interface DietProfileSummary {
    /** Daily calorie target in kcal. */
    targetCalories: number;
    /** Daily protein target in grams. */
    targetProteinG: number;
    /** Daily fat target in grams. */
    targetFatsG: number;
    /** Daily carbohydrate target in grams. */
    targetCarbsG: number;
    /** Meal types the user eats during the day. */
    preferredMealTypes: MealType[];
}
