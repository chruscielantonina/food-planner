import type { MealType } from './diary';

/**
 * Product stored in the pantry. Besides the amount and expiration date it contains the number of days left and
 * a status calculated for the current day.
 */
export interface PantryItemResponse {
    /** Unique identifier of the product. */
    id: string;
    /** Id of the ingredient, or null for a product with a custom name. */
    ingredientId: string | null;
    /** Main name of the ingredient, or the custom name. */
    name: string;
    /** English name of the ingredient, or null for a product with a custom name. */
    nameEn?: string | null;
    /** True for a product with a custom name. The backend sends this value as `custom`. */
    isCustom?: boolean;
    /** True for a product with a custom name; read it with `isCustomPantryItem`. */
    custom?: boolean;
    /** Available amount in the given unit. */
    amount: number;
    /** Unit of the amount. */
    unit: string | null;
    /** Expiration date in the `YYYY-MM-DD` format, or null when not set. */
    expirationDate: string | null;
    /** Number of days until expiration; negative for expired products. */
    daysUntilExpiration: number | null;
    /** Expiration status: `EXPIRED`, `EXPIRING_SOON` (within 3 days), `FRESH` or `NO_EXPIRATION`. */
    expirationStatus: string | null;
}

/** Whole pantry of the user, with the products and their counters. */
export interface PantryResponse {
    /** Unique identifier of the pantry. */
    id: string;
    /** Date and time of the last change. */
    updatedAt: string | null;
    /** Number of all products. */
    totalItems: number;
    /** Number of expired products. */
    expiredCount: number;
    /** Number of products that expire within 3 days. */
    expiringSoonCount: number;
    /** Products in the pantry. */
    items: PantryItemResponse[];
}

/**
 * Data of a new pantry product. It is either an ingredient from the database or a product with a custom name.
 */
export interface PantryItemRequest {
    /** Id of the ingredient. */
    ingredientId?: string | null;
    /** Name of a product that is not in the database. */
    customName?: string | null;
    /** Amount in the given unit. */
    amount: number;
    /** Unit of the amount. */
    unit?: string | null;
    /** Optional expiration date in the `YYYY-MM-DD` format. */
    expirationDate?: string | null;
}

/** Changes of a pantry product. Fields that are not given stay unchanged. */
export interface PantryItemUpdateRequest {
    /** New amount. */
    amount?: number;
    /** New unit of the amount. */
    unit?: string | null;
    /** New name of a product with a custom name. */
    customName?: string | null;
    /** New expiration date in the `YYYY-MM-DD` format. */
    expirationDate?: string | null;
    /** True removes the date. It is needed because an empty `expirationDate` means no change. */
    clearExpirationDate?: boolean;
}

/** Product that a meal would take from the pantry. */
export interface PantryConsumptionItem {
    /** Id of the ingredient. */
    ingredientId: string;
    /** Main name of the ingredient. */
    name: string;
    /** English name of the ingredient. */
    nameEn: string | null;
    /** Grams the meal needs. */
    requiredGrams: number;
    /** Grams that will be taken from the pantry (limited by the stock). */
    deductGrams: number;
    /** Weight of one piece in grams, or null when unknown. */
    pieceWeightG: number | null;
    /** Weight of one package in grams, or null when unknown. */
    packageWeightG: number | null;
    /** Usable stock in the units it is kept in. */
    stock: { amount: number; unit: string }[];
    /** Usable stock in grams. */
    stockGrams: number;
    /** Earliest expiration date of the usable stock, or null when not set. */
    earliestExpiration: string | null;
    /** True when the earliest date is within 3 days. */
    expiringSoon: boolean;
}

/** Products that a single meal or ingredient would take from the pantry. */
export interface PantryConsumptionGroup {
    /** Id of the schedule entry, or null for a diary entry that is not saved yet. */
    scheduledMealId: string | null;
    /** Main name of the meal or ingredient. */
    name: string;
    /** English name of the meal or ingredient. */
    nameEn: string | null;
    /** Meal type of the entry, or null when it is not saved yet. */
    mealType: MealType | null;
    /** Date of the entry, or null when it is not saved yet. */
    scheduledDate: string | null;
    /** Number of portions eaten by the user, or grams of a single ingredient. */
    servings: number;
    /** Unit of the amount: `portion` for meals, `g` for a single ingredient. */
    unit: string;
    /** Number of all portions of a batch cooked on this day, or null for ordinary meals. */
    batchServings: number | null;
    /** Ingredients available in the pantry. */
    items: PantryConsumptionItem[];
    /** Ingredients with no usable stock in the pantry. */
    missing: { ingredientId: string; name: string; nameEn: string | null }[];
}

/**
 * Preview of the products that would be deducted from the pantry, shown before a meal is moved or added to the
 * diary.
 */
export interface PantryConsumptionPreview {
    /** Products grouped by meal. */
    groups: PantryConsumptionGroup[];
}

/** Product that the user decided not to deduct from the pantry. */
export interface PantryConsumeSkipped {
    /** Id of the schedule entry, or null when it is not saved yet. */
    scheduledMealId: string | null;
    /** Id of the ingredient. */
    ingredientId: string;
}

/**
 * Checks if there is anything to deduct from the pantry.
 *
 * @param preview - the preview returned by the backend, if any
 * @returns true when at least one product can be deducted
 */
export function hasPantryConsumption(preview: PantryConsumptionPreview | null | undefined): boolean {
    return Boolean(preview?.groups.some((group) => group.items.length > 0));
}

/**
 * Checks if a product has a custom name and does not come from the database.
 *
 * @param item - the pantry product
 * @returns true for a product with a custom name
 */
export function isCustomPantryItem(item: PantryItemResponse): boolean {
    if (typeof item.custom === 'boolean') return item.custom;
    if (typeof item.isCustom === 'boolean') return item.isCustom;
    return !item.ingredientId;
}
