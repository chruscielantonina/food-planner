package com.chrus.foodplanner.util;

import com.chrus.foodplanner.model.Ingredient;
import com.chrus.foodplanner.model.Meal;
import com.chrus.foodplanner.model.MealIngredient;
import com.chrus.foodplanner.model.ScheduledMeal;
import com.chrus.foodplanner.model.ScheduledMealIngredient;

import java.util.ArrayList;
import java.util.List;

/**
 * Resolves which ingredients a scheduled meal is made of. An entry normally uses its meal's
 * recipe; when the user changed the ingredients of this one entry, the changed list is used instead.
 * Every amount is returned in grams for one serving.
 */
public final class EntryIngredients {

    /**
     * An ingredient with its amount for one serving.
     *
     * @param ingredient      the ingredient
     * @param gramsPerServing the amount in grams for one serving
     */
    public record Item(Ingredient ingredient, double gramsPerServing) {
    }

    /** Private constructor, because the class contains only static methods. */
    private EntryIngredients() {
    }

    /**
     * Returns the ingredients of one serving of a meal's recipe.
     *
     * @param meal the meal whose recipe is used
     * @return a list of ingredients, empty if the meal has none
     */
    public static List<Item> forRecipe(Meal meal) {
        List<Item> items = new ArrayList<>();
        if (meal == null || meal.getIngredients() == null) {
            return items;
        }
        int defaultServings = Math.max(1, meal.getDefaultServings());
        for (MealIngredient mi : meal.getIngredients()) {
            if (mi.getIngredient() != null) {
                items.add(new Item(mi.getIngredient(), mi.getWeightG() / defaultServings));
            }
        }
        return items;
    }

    /**
     * Returns the ingredients of one serving of a scheduled meal: the changed list when the user edited it,
     * otherwise the recipe. Entries with a single ingredient instead of a meal return an empty list.
     *
     * @param entry the schedule entry
     * @return a list of ingredients used by the entry
     */
    public static List<Item> forEntry(ScheduledMeal entry) {
        if (entry.getMeal() == null) {
            return new ArrayList<>();
        }
        if (!entry.hasCustomIngredients()) {
            return forRecipe(entry.getMeal());
        }
        List<Item> items = new ArrayList<>();
        for (ScheduledMealIngredient smi : entry.getCustomIngredients()) {
            if (smi.getIngredient() != null) {
                items.add(new Item(smi.getIngredient(), smi.getGramsPerServing()));
            }
        }
        return items;
    }
}
