export interface Ingredient {
    id: string;
    barcode: string | null;
    name: string;
    nameEn: string | null;
    brand: string | null;
    calories100g: number | null;
    protein100g: number | null;
    fats100g: number | null;
    carbs100g: number | null;
    vitaminA100g: number | null;
    vitaminC100g: number | null;
    vitaminD100g: number | null;
    vitaminE100g: number | null;
    vitaminB12100g: number | null;
    packageWeightG: number | null;
    servingWeightG: number | null;
    pieceWeightG: number | null;
    verified: boolean;
    userId: string | null;
}

export interface IngredientPayload {
    barcode: string | null;
    name: string;
    nameEn: string | null;
    brand: string | null;
    calories100g: number;
    protein100g: number;
    fats100g: number;
    carbs100g: number;
    vitaminA100g: number | null;
    vitaminC100g: number | null;
    vitaminD100g: number | null;
    vitaminE100g: number | null;
    vitaminB12100g: number | null;
    packageWeightG: number | null;
    servingWeightG: number | null;
    pieceWeightG: number | null;
}