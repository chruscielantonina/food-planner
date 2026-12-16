/**
 * Text search over ingredients used by every ingredient picker.
 * Matches the Polish or English name, the brand, or the barcode
 * (spaces and dashes in a typed barcode are ignored).
 */
export interface SearchableIngredient {
    name: string;
    nameEn?: string | null;
    brand?: string | null;
    barcode?: string | null;
}

export function matchesIngredientQuery(ingredient: SearchableIngredient, rawQuery: string): boolean {
    const query = rawQuery.trim().toLowerCase();
    if (!query) return true;
    if (
        ingredient.name.toLowerCase().includes(query) ||
        (ingredient.nameEn?.toLowerCase().includes(query) ?? false) ||
        (ingredient.brand?.toLowerCase().includes(query) ?? false)
    ) {
        return true;
    }
    const digits = query.replace(/[\s-]/g, '');
    return digits.length > 0 && (ingredient.barcode?.includes(digits) ?? false);
}
