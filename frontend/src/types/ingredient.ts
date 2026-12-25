/**
 * Ingredient from the shared database. It contains nutrition values per 100 g and optional weights that let the
 * user give amounts in packages, servings or pieces.
 */
export interface Ingredient {
    /** Unique identifier of the ingredient. */
    id: string;
    /** Optional barcode of the product. */
    barcode: string | null;
    /** Main name of the ingredient. */
    name: string;
    /** English name of the ingredient. */
    nameEn: string | null;
    /** Optional brand of the product. */
    brand: string | null;
    /** Energy value in kcal per 100 g. */
    calories100g: number | null;
    /** Protein in grams per 100 g. */
    protein100g: number | null;
    /** Fat in grams per 100 g. */
    fats100g: number | null;
    /** Carbohydrates in grams per 100 g. */
    carbs100g: number | null;
    /** Vitamin A in micrograms per 100 g. */
    vitaminA100g: number | null;
    /** Vitamin C in milligrams per 100 g. */
    vitaminC100g: number | null;
    /** Vitamin D in micrograms per 100 g. */
    vitaminD100g: number | null;
    /** Vitamin E in milligrams per 100 g. */
    vitaminE100g: number | null;
    /** Vitamin B12 in micrograms per 100 g. */
    vitaminB12100g: number | null;
    /** Optional weight of one package in grams. */
    packageWeightG: number | null;
    /** Optional weight of one serving in grams. */
    servingWeightG: number | null;
    /** Optional weight of one piece in grams. */
    pieceWeightG: number | null;
    /** True when the ingredient was verified by an administrator. */
    verified: boolean;
    /** Id of the user who added the ingredient, or null when it has no author. */
    userId: string | null;
}

/** Data sent when an ingredient is added or edited. */
export interface IngredientPayload {
    /** Optional barcode of the product. */
    barcode: string | null;
    /** Main name of the ingredient. */
    name: string;
    /** English name of the ingredient. */
    nameEn: string | null;
    /** Optional brand of the product. */
    brand: string | null;
    /** Energy value in kcal per 100 g. */
    calories100g: number;
    /** Protein in grams per 100 g. */
    protein100g: number;
    /** Fat in grams per 100 g. */
    fats100g: number;
    /** Carbohydrates in grams per 100 g. */
    carbs100g: number;
    /** Vitamin A in micrograms per 100 g. */
    vitaminA100g: number | null;
    /** Vitamin C in milligrams per 100 g. */
    vitaminC100g: number | null;
    /** Vitamin D in micrograms per 100 g. */
    vitaminD100g: number | null;
    /** Vitamin E in milligrams per 100 g. */
    vitaminE100g: number | null;
    /** Vitamin B12 in micrograms per 100 g. */
    vitaminB12100g: number | null;
    /** Optional weight of one package in grams. */
    packageWeightG: number | null;
    /** Optional weight of one serving in grams. */
    servingWeightG: number | null;
    /** Optional weight of one piece in grams. */
    pieceWeightG: number | null;
}