package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealTypeEnum;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing pantry products that meals would use up, grouped by meal.
 * Only ingredients with usable (non-expired) stock are listed as items; the rest are listed as missing.
 */
@Data
@Builder
public class PantryConsumptionPreviewResponse {

    /** Products grouped by the meal that would use them. */
    private List<Group> groups;

    /** Products that would be used up by a single meal or standalone ingredient. */
    @Data
    @Builder
    public static class Group {

        /** ID of the schedule entry. Null for an entry that is not saved yet (added in the diary). */
        private UUID scheduledMealId;

        /** Main name of the meal or ingredient. */
        private String name;

        /** English name of the meal or ingredient. */
        private String nameEn;

        /** Type of the meal during the day. Null for an entry that is not saved yet. */
        private MealTypeEnum mealType;

        /** Date of the entry. Null for an entry that is not saved yet. */
        private LocalDate scheduledDate;

        /** Portions eaten by the user, or grams of a single ingredient. */
        private double servings;

        /** "portion" for meals, "g" for a single ingredient. */
        private String unit;

        /** Total portions of a meal prep batch cooked on this day. Null for ordinary meals. */
        private Double batchServings;

        /** Ingredients available in the pantry. */
        private List<Item> items;

        /** Ingredients with no usable stock in the pantry. */
        private List<Missing> missing;
    }

    /** An ingredient of the meal that is available in the pantry. */
    @Data
    @Builder
    public static class Item {

        /** ID of the ingredient. */
        private UUID ingredientId;

        /** Main name of the ingredient. */
        private String name;

        /** English name of the ingredient. */
        private String nameEn;

        /** Grams the meal needs. */
        private double requiredGrams;

        /** Grams that will be taken from the pantry (limited by the stock). */
        private double deductGrams;

        /** Weight of one piece in grams. Null when unknown. */
        private Double pieceWeightG;

        /** Weight of the whole package in grams. Null when unknown. */
        private Double packageWeightG;

        /** Usable stock in the units it is kept in. */
        private List<StockAmount> stock;

        /** Usable stock in grams. */
        private double stockGrams;

        /** Earliest expiration date among the usable stock. Null when no date was set. */
        private LocalDate earliestExpiration;

        /** True when the earliest expiration date is within the next 3 days. */
        private boolean expiringSoon;
    }

    /** Amount of a pantry product in one of the units it is kept in. */
    @Data
    @Builder
    public static class StockAmount {

        /** Available amount, expressed in {@link #unit}. */
        private double amount;

        /** Unit of the amount, for example grams or pieces. */
        private String unit;
    }

    /** An ingredient of the meal that is not available in the pantry. */
    @Data
    @Builder
    public static class Missing {

        /** ID of the ingredient. */
        private UUID ingredientId;

        /** Main name of the ingredient. */
        private String name;

        /** English name of the ingredient. */
        private String nameEn;
    }
}
