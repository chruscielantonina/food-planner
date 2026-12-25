/**
 * Product on a shopping list. Besides the amount to buy it shows how much of the product is already in the
 * pantry.
 */
export interface ShoppingListItemResponse {
    /** Unique identifier of the item. */
    id: string;
    /** Id of the ingredient, or null for a product with a custom name. */
    ingredientId: string | null;
    /** Main name of the ingredient, or the custom name. */
    name: string;
    /** English name of the ingredient, or null for a product with a custom name. */
    nameEn?: string | null;
    /** True for a product with a custom name. The backend sends this value as `custom`. */
    isCustom?: boolean;
    /** True for a product with a custom name; read it with `isCustomShoppingItem`. */
    custom?: boolean;
    /** Amount to buy in the given unit. */
    amount: number;
    /** Unit of the amount. */
    unit: string;
    /** True when the product is marked as bought. The backend sends this value as `bought`. */
    isBought?: boolean;
    /** True when the product is marked as bought; read it with `isShoppingItemBought`. */
    bought?: boolean;
    /** Amount available in the pantry, not expired, in the unit of this item. */
    inPantryAmount: number;
    /** Part of `inPantryAmount` that was already subtracted from the amount to buy. */
    pantryDeductedAmount?: number;
}

/** Shopping list with its products and counters that show the progress of shopping. */
export interface ShoppingListResponse {
    /** Unique identifier of the list. */
    id: string;
    /** Name of the list. */
    name: string;
    /** First day of the date range; empty for a list without dates. */
    dateFrom: string;
    /** Last day of the date range; empty for a list without dates. */
    dateTo: string;
    /** Date and time when the list was created. */
    createdAt: string | null;
    /** Number of all products on the list. */
    totalItems: number;
    /** Number of products marked as bought. */
    boughtItems: number;
    /** Products on the list. */
    items: ShoppingListItemResponse[];
}

/** Options for generating a shopping list from the meal plan. */
export interface ShoppingListGenerateRequest {
    /** Optional name; when empty, it is created from the dates. */
    name?: string | null;
    /** First day of the range in the `YYYY-MM-DD` format. */
    dateFrom: string;
    /** Last day of the range in the `YYYY-MM-DD` format. */
    dateTo: string;
    /** True when products from the pantry are subtracted from the list. */
    subtractPantry: boolean;
}

/** Data of a new, empty shopping list. All fields are optional. */
export interface ShoppingListCreateRequest {
    /** Name of the list; a default one is used when empty. */
    name?: string | null;
    /** First day of the date range. */
    dateFrom?: string | null;
    /** Last day of the date range. */
    dateTo?: string | null;
}

/** Change of a shopping list. */
export interface ShoppingListUpdateRequest {
    /** New name of the list. */
    name: string;
}

/** Data of a new item. It is either an ingredient from the database or a product with a custom name. */
export interface ShoppingListItemRequest {
    /** Id of the ingredient. */
    ingredientId?: string | null;
    /** Name of a product that is not in the database. */
    customName?: string | null;
    /** Amount to buy in the given unit. */
    amount: number;
    /** Unit of the amount. */
    unit?: string | null;
}

/** Changes of an item. Fields that are not given stay unchanged. */
export interface ShoppingListItemUpdateRequest {
    /** New amount to buy. */
    amount?: number;
    /** New unit of the amount. */
    unit?: string | null;
    /** New name of a product with a custom name. */
    customName?: string | null;
    /** New bought status. */
    isBought?: boolean;
}

/** Expiration dates used when bought products are moved to the pantry. */
export interface TransferToPantryRequest {
    /** Optional date for products without their own one. */
    defaultExpirationDate?: string | null;
    /** Optional dates of single products. */
    itemExpirations?: { itemId: string; expirationDate: string | null }[];
}

/** Result of moving bought products to the pantry. */
export interface TransferToPantryResponse {
    /** Number of moved products. */
    transferredCount: number;
}

/**
 * Checks if an item is marked as bought.
 *
 * @param item - the item of the shopping list
 * @returns true when the product was bought
 */
export function isShoppingItemBought(item: ShoppingListItemResponse): boolean {
    if (typeof item.bought === 'boolean') return item.bought;
    return Boolean(item.isBought);
}

/**
 * Checks if an item has a custom name and does not come from the database.
 *
 * @param item - the item of the shopping list
 * @returns true for a product with a custom name
 */
export function isCustomShoppingItem(item: ShoppingListItemResponse): boolean {
    if (typeof item.custom === 'boolean') return item.custom;
    if (typeof item.isCustom === 'boolean') return item.isCustom;
    return !item.ingredientId;
}

/**
 * Calculates how much of the pantry stock was not subtracted from the item yet, so it can still reduce the
 * amount to buy.
 *
 * @param item - the item of the shopping list
 * @returns the amount in the unit of the item, never below 0
 */
export function getFreePantryAmount(item: ShoppingListItemResponse): number {
    const free = item.inPantryAmount - (item.pantryDeductedAmount ?? 0);
    return Math.max(0, Math.round(free * 100) / 100);
}

/**
 * Builds the same default list name as the backend, e.g. `21.12.2026 - 27.12.2026`, or a single date for one
 * day. It is used as a hint in the name field.
 *
 * @param dateFrom - the first day in the `YYYY-MM-DD` format
 * @param dateTo - the last day in the `YYYY-MM-DD` format
 * @returns the name, or empty text when there is no first day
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