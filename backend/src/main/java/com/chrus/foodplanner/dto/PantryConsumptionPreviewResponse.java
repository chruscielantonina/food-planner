package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealTypeEnum;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Pantry products that meals would use up, grouped by meal.
 * Only ingredients with usable (non-expired) stock are listed as items; the rest are listed as missing.
 */
@Data
@Builder
public class PantryConsumptionPreviewResponse {

    private List<Group> groups;

    @Data
    @Builder
    public static class Group {
        /** Null for an entry that is not saved yet (added in the diary) */
        private UUID scheduledMealId;
        private String name;
        private String nameEn;
        private MealTypeEnum mealType;
        private LocalDate scheduledDate;
        /** Portions eaten by the user, or grams of a single ingredient */
        private double servings;
        /** "portion" for meals, "g" for a single ingredient */
        private String unit;
        /** Total portions of a meal prep batch cooked on this day; null for ordinary meals */
        private Double batchServings;
        private List<Item> items;
        private List<Missing> missing;
    }

    @Data
    @Builder
    public static class Item {
        private UUID ingredientId;
        private String name;
        private String nameEn;
        /** Grams the meal needs */
        private double requiredGrams;
        /** Grams that will be taken from the pantry (limited by the stock) */
        private double deductGrams;
        private Double pieceWeightG;
        private Double packageWeightG;
        /** Usable stock in the units it is kept in */
        private List<StockAmount> stock;
        /** Usable stock in grams */
        private double stockGrams;
        private LocalDate earliestExpiration;
        private boolean expiringSoon;
    }

    @Data
    @Builder
    public static class StockAmount {
        private double amount;
        private String unit;
    }

    @Data
    @Builder
    public static class Missing {
        private UUID ingredientId;
        private String name;
        private String nameEn;
    }
}
