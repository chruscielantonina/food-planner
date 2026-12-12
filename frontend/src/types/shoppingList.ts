export interface ShoppingListItemResponse {
    id: string;
    ingredientId: string | null;
    name: string;
    /** English ingredient name; null for custom (non-catalog) products */
    nameEn?: string | null;
    // Lombok boolean getters (isCustom / isBought) are serialized by Jackson without the "is" prefix
    isCustom?: boolean;
    custom?: boolean;
    amount: number;
    unit: string;
    isBought?: boolean;
    bought?: boolean;
    inPantryAmount: number;
    // Part of inPantryAmount already subtracted from amount (during generation or "deduct pantry")
    pantryDeductedAmount?: number;
}

export interface ShoppingListResponse {
    id: string;
    name: string;
    dateFrom: string;
    dateTo: string;
    createdAt: string | null;
    totalItems: number;
    boughtItems: number;
    items: ShoppingListItemResponse[];
}

export interface ShoppingListGenerateRequest {
    name?: string | null;
    dateFrom: string;
    dateTo: string;
    subtractPantry: boolean;
}

export interface ShoppingListCreateRequest {
    name?: string | null;
    dateFrom?: string | null;
    dateTo?: string | null;
}

export interface ShoppingListUpdateRequest {
    name: string;
}

export interface ShoppingListItemRequest {
    ingredientId?: string | null;
    customName?: string | null;
    amount: number;
    unit?: string | null;
}

export interface ShoppingListItemUpdateRequest {
    amount?: number;
    unit?: string | null;
    customName?: string | null;
    isBought?: boolean;
}

export interface TransferToPantryRequest {
    defaultExpirationDate?: string | null;
    itemExpirations?: { itemId: string; expirationDate: string | null }[];
}

export interface TransferToPantryResponse {
    transferredCount: number;
}

export function isShoppingItemBought(item: ShoppingListItemResponse): boolean {
    if (typeof item.bought === 'boolean') return item.bought;
    return Boolean(item.isBought);
}

export function isCustomShoppingItem(item: ShoppingListItemResponse): boolean {
    if (typeof item.custom === 'boolean') return item.custom;
    if (typeof item.isCustom === 'boolean') return item.isCustom;
    return !item.ingredientId;
}

/**
 * Pantry stock that has not been subtracted from the item yet, i.e. what can still reduce the amount.
 */
export function getFreePantryAmount(item: ShoppingListItemResponse): number {
    const free = item.inPantryAmount - (item.pantryDeductedAmount ?? 0);
    return Math.max(0, Math.round(free * 100) / 100);
}

/**
 * Builds the same default list name as the backend ("dd.MM.yyyy - dd.MM.yyyy",
 * or a single date when the range is one day), used as an input placeholder.
 */
export function buildDefaultListName(dateFrom: string, dateTo: string): string {
    const fmt = (key: string) => {
        const [y, m, d] = key.split('-');
        return y && m && d ? `${d}.${m}.${y}` : key;
    };
    if (!dateFrom) return '';
    if (!dateTo || dateFrom === dateTo) return fmt(dateFrom);
    return `${fmt(dateFrom)} - ${fmt(dateTo)}`;
}