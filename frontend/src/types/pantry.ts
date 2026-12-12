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

export function isCustomPantryItem(item: PantryItemResponse): boolean {
    if (typeof item.custom === 'boolean') return item.custom;
    if (typeof item.isCustom === 'boolean') return item.isCustom;
    return !item.ingredientId;
}