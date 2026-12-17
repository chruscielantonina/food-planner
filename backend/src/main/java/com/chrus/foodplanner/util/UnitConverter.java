package com.chrus.foodplanner.util;

import com.chrus.foodplanner.model.Ingredient;

import java.util.Locale;

/**
 * Converts product amounts between units. Mass and volume units have fixed factors
 * (1 ml is treated as 1 g), while pieces, packages and portions use the ingredient's own weights.
 * Shared by the shopping list and the pantry, so both count stock the same way.
 */
public final class UnitConverter {

    private UnitConverter() {
    }

    /**
     * Converts an amount between units of the same product. Identical units need no conversion.
     * Otherwise both units go through grams.
     *
     * @return the converted amount, or null when either unit cannot be expressed in grams
     */
    public static Double convert(double amount, String fromUnit, String toUnit, Ingredient ingredient) {
        String from = normalize(fromUnit);
        String to = normalize(toUnit);
        if (from.equals(to)) {
            return amount;
        }
        Double fromGrams = gramsPerUnit(from, ingredient);
        Double toGrams = gramsPerUnit(to, ingredient);
        if (fromGrams == null || toGrams == null) {
            return null;
        }
        return amount * fromGrams / toGrams;
    }

    /**
     * Converts an amount to grams, or returns null when the unit has no known weight for this product.
     */
    public static Double toGrams(double amount, String unit, Ingredient ingredient) {
        Double grams = gramsPerUnit(normalize(unit), ingredient);
        return grams != null ? amount * grams : null;
    }

    /**
     * Lower-cases a unit and drops a trailing dot, so "szt." and "Szt" are treated the same.
     */
    public static String normalize(String unit) {
        if (unit == null) {
            return "";
        }
        String normalized = unit.trim().toLowerCase(Locale.ROOT);
        return normalized.endsWith(".") ? normalized.substring(0, normalized.length() - 1) : normalized;
    }

    /*
     * Weight in grams of one unit, or null when it is unknown for this product.
     */
    private static Double gramsPerUnit(String normalizedUnit, Ingredient ingredient) {
        switch (normalizedUnit) {
            case "g", "gr", "gram", "gramy", "ml" -> {
                return 1.0;
            }
            case "dag" -> {
                return 10.0;
            }
            case "kg", "l" -> {
                return 1000.0;
            }
            case "szt", "sztuka", "sztuki", "sztuk", "pc", "pcs", "piece", "pieces" -> {
                return ingredient != null ? positiveOrNull(ingredient.getPieceWeightG()) : null;
            }
            case "opak", "opakowanie", "opakowania", "pkg", "package" -> {
                return ingredient != null ? positiveOrNull(ingredient.getPackageWeightG()) : null;
            }
            case "porcja", "porcje", "porcji", "portion", "portions" -> {
                return ingredient != null ? positiveOrNull(ingredient.getServingWeightG()) : null;
            }
            default -> {
                return null;
            }
        }
    }

    private static Double positiveOrNull(Double value) {
        return value != null && value > 0 ? value : null;
    }
}
