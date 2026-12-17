import type { MealType } from './diary';

export interface PantryItemResponse {
    id: string;
    ingredientId: string | null;
    name: string;
    /** English ingredient name; null for custom (non-catalog) products */
    nameEn?: string | null;
    isCustom?: boolean;
    custom?: boolean;
    amount: number;
    unit: string | null;
    expirationDate: string | null;
    daysUntilExpiration: number | null;
    expirationStatus: string | null;
}

export interface PantryResponse {
    id: string;
    updatedAt: string | null;
    totalItems: number;
    expiredCount: number;
    expiringSoonCount: number;
    items: PantryItemResponse[];
}

export interface PantryItemRequest {
    ingredientId?: string | null;
    customName?: string | null;
    amount: number;
    unit?: string | null;
    expirationDate?: string | null;
}

export interface PantryItemUpdateRequest {
    amount?: number;
    unit?: string | null;
    customName?: string | null;
    expirationDate?: string | null;
    clearExpirationDate?: boolean;
}

/** One product a meal would take from the pantry */
export interface PantryConsumptionItem {
    ingredientId: string;
    name: string;
    nameEn: string | null;
    /** Grams the meal needs */
    requiredGrams: number;
    /** Grams that will be taken from the pantry (limited by the stock) */
    deductGrams: number;
    pieceWeightG: number | null;
    packageWeightG: number | null;
    /** Usable stock in the units it is kept in */
    stock: { amount: number; unit: string }[];
    stockGrams: number;
    earliestExpiration: string | null;
    expiringSoon: boolean;
}

export interface PantryConsumptionGroup {
    /** Null for a diary entry that is not saved yet */
    scheduledMealId: string | null;
    name: string;
    nameEn: string | null;
    mealType: MealType | null;
    scheduledDate: string | null;
    servings: number;
    /** "portion" for meals, "g" for a single ingredient */
    unit: string;
    /** Total portions of a meal prep batch cooked on this day */
    batchServings: number | null;
    items: PantryConsumptionItem[];
    missing: { ingredientId: string; name: string; nameEn: string | null }[];
}

export interface PantryConsumptionPreview {
    groups: PantryConsumptionGroup[];
}

export interface PantryConsumeSkipped {
    scheduledMealId: string | null;
    ingredientId: string;
}

export function hasPantryConsumption(preview: PantryConsumptionPreview | null | undefined): boolean {
    return Boolean(preview?.groups.some((group) => group.items.length > 0));
}

export function isCustomPantryItem(item: PantryItemResponse): boolean {
    if (typeof item.custom === 'boolean') return item.custom;
    if (typeof item.isCustom === 'boolean') return item.isCustom;
    return !item.ingredientId;
}
