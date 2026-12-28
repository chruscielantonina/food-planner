package com.chrus.foodplanner.util;

import com.chrus.foodplanner.model.Ingredient;
import com.chrus.foodplanner.model.PantryItem;
import com.chrus.foodplanner.model.ScheduledMeal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Calculates which part of the pantry is still free when some of it is needed for meals planned earlier.
 * Nothing is saved: the reserved amounts are worked out from the schedule each time they are needed.
 * Shared by the plan generator and the shopping list, so both see the same free stock.
 */
public final class PantryReservation {

    /** Amounts up to this value are treated as zero, which absorbs rounding errors. */
    private static final double EPSILON = 0.005;

    /** Private constructor, because the class contains only static methods. */
    private PantryReservation() {
    }

    /**
     * Returns the pantry stock left after setting aside the ingredients of the given planned meals.
     * Rows are used in the given order, so they should start with the earliest expiration date. Fully reserved
     * rows are left out, and partly reserved ones are replaced with copies, so the saved rows never change.
     * Custom products and rows without a known weight cannot be reserved and are returned as they are.
     *
     * @param pantryItems    the usable pantry rows
     * @param plannedEntries the schedule entries whose ingredients are set aside
     * @return the pantry rows with the amounts that are still free
     */
    public static List<PantryItem> freeItems(List<PantryItem> pantryItems, List<ScheduledMeal> plannedEntries) {
        Map<UUID, Double> reservedGrams = reservedGrams(plannedEntries);
        if (reservedGrams.isEmpty()) {
            return pantryItems;
        }

        List<PantryItem> freeItems = new ArrayList<>();
        for (PantryItem item : pantryItems) {
            Ingredient ingredient = item.getIngredient();
            double toReserve = ingredient != null ? reservedGrams.getOrDefault(ingredient.getId(), 0.0) : 0.0;
            Double itemGrams = UnitConverter.toGrams(item.getAmount(), item.getUnit(), ingredient);
            if (toReserve <= EPSILON || itemGrams == null || itemGrams <= 0) {
                freeItems.add(item);
                continue;
            }

            double taken = Math.min(itemGrams, toReserve);
            reservedGrams.put(ingredient.getId(), toReserve - taken);
            if (itemGrams - taken > EPSILON) {
                freeItems.add(copyWithAmount(item, item.getAmount() * (itemGrams - taken) / itemGrams));
            }
        }
        return freeItems;
    }

    /**
     * Sums the grams of every ingredient needed by the given entries. Entries that are already in the diary
     * are skipped, because their products have left the pantry. A meal prep batch is counted once,
     * as a whole, with its cooking-day entry.
     *
     * @param plannedEntries the schedule entries whose ingredients are summed
     * @return the needed grams by ingredient ID
     */
    public static Map<UUID, Double> reservedGrams(List<ScheduledMeal> plannedEntries) {
        Map<UUID, Double> grams = new HashMap<>();
        for (ScheduledMeal entry : plannedEntries) {
            if (entry.isEaten() || entry.isAddedInDiary()) {
                continue;
            }
            if (entry.getIngredient() != null) {
                grams.merge(entry.getIngredient().getId(), entry.getServings(), Double::sum);
                continue;
            }
            if (entry.getBatch() != null && !entry.isPrepDay()) {
                continue;
            }
            double servings = entry.getBatch() != null ? entry.getBatch().getTotalServings() : entry.getServings();
            for (EntryIngredients.Item item : EntryIngredients.forEntry(entry)) {
                grams.merge(item.ingredient().getId(), item.gramsPerServing() * servings, Double::sum);
            }
        }
        return grams;
    }

    /** Creates an unsaved copy of a pantry row with a different amount. */
    private static PantryItem copyWithAmount(PantryItem item, double amount) {
        PantryItem copy = new PantryItem();
        copy.setId(item.getId());
        copy.setPantry(item.getPantry());
        copy.setIngredient(item.getIngredient());
        copy.setCustomName(item.getCustomName());
        copy.setAmount(amount);
        copy.setUnit(item.getUnit());
        copy.setExpirationDate(item.getExpirationDate());
        return copy;
    }
}
