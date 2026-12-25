/**
 * Ingredient data used by the text search. It contains only the fields that are compared with the query, so
 * different ingredient types can be searched in the same way.
 */
export interface SearchableIngredient {
    /** Main name of the ingredient. */
    name: string;
    /** English name of the ingredient. */
    nameEn?: string | null;
    /** Brand of the product. */
    brand?: string | null;
    /** Barcode of the product. */
    barcode?: string | null;
}

/**
 * Checks if an ingredient matches the search text. The names, the brand and the barcode are compared; letter
 * case is ignored, and so are spaces and dashes in a barcode.
 *
 * @param ingredient - the ingredient to check
 * @param rawQuery - the text typed by the user
 * @returns true when the ingredient matches or the text is empty
 */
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