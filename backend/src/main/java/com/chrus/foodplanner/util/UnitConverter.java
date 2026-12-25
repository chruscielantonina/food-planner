package com.chrus.foodplanner.util;

import com.chrus.foodplanner.model.Ingredient;

import java.util.Locale;

/**
 * Converts product amounts between units. Mass and volume units have fixed factors
 * (1 ml is treated as 1 g), while pieces, packages and portions use the ingredient's own weights.
 * Shared by the shopping list and the pantry, so both count stock the same way.
 */
public final class UnitConverter {

    /** Private constructor, because the class contains only static methods. */
    private UnitConverter() {
    }

    /**
     * Converts an amount between units of the same product. Identical units need no conversion.
     * Otherwise both units go through grams.
     *
     * @param amount     the amount to convert
     * @param fromUnit   the current unit
     * @param toUnit     the target unit
     * @param ingredient the ingredient whose weights are used, or null for a custom product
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
     * Converts an amount to grams.
     *
     * @param amount     the amount to convert
     * @param unit       the unit of the amount
     * @param ingredient the ingredient whose weights are used, or null for a custom product
     * @return the amount in grams, or null when the unit has no known weight for this product
     */
    public static Double toGrams(double amount, String unit, Ingredient ingredient) {
        Double grams = gramsPerUnit(normalize(unit), ingredient);
        return grams != null ? amount * grams : null;
    }

    /**
     * Lower-cases a unit and drops a trailing dot, so "szt." and "Szt" are treated the same.
     *
     * @param unit the unit to normalize
     * @return the normalized unit, or an empty text when it is null
     */
    public static String normalize(String unit) {
        if (unit == null) {
            return "";
        }
        String normalized = unit.trim().toLowerCase(Locale.ROOT);
        return normalized.endsWith(".") ? normalized.substring(0, normalized.length() - 1) : normalized;
    }

    /** Returns the weight in grams of one unit, or null when it is unknown for this product. */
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

    /** Returns the value only if it is greater than zero, otherwise null. */
    private static Double positiveOrNull(Double value) {
        return value != null && value > 0 ? value : null;
    }
}
