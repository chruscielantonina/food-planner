package com.chrus.foodplanner.util;

import com.chrus.foodplanner.model.ScheduledMeal;

import java.util.Comparator;
import java.util.List;

/**
 * Decides which schedule entry of a meal prep batch is the cooking day. The ingredients of the whole batch
 * are bought, reserved and taken out of the pantry together with this one entry, so a batch with any entries
 * always needs exactly one.
 */
public final class PrepDay {

    /** Order of the entries in time: by date and then by the meal of the day. */
    private static final Comparator<ScheduledMeal> BY_TIME =
            Comparator.comparing(ScheduledMeal::getScheduledDate).thenComparing(ScheduledMeal::getMealType);

    /** Private constructor, because the class contains only static methods. */
    private PrepDay() {
    }

    /**
     * Marks the earliest entry of a batch as the cooking day and clears the mark from the others.
     * A cooking day that is already in the diary stays unchanged, because the products of the batch have been
     * taken out of the pantry with it. Otherwise entries that are not in the diary yet go first,
     * so the products can still be taken out of the pantry when the marked entry is moved there.
     *
     * @param batchEntries all schedule entries of one batch
     */
    public static void mark(List<ScheduledMeal> batchEntries) {
        ScheduledMeal prepDay = batchEntries.stream()
                .filter(entry -> entry.isPrepDay() && entry.isEaten())
                .findFirst()
                .or(() -> batchEntries.stream().filter(entry -> !entry.isEaten()).min(BY_TIME))
                .or(() -> batchEntries.stream().min(BY_TIME))
                .orElse(null);
        for (ScheduledMeal entry : batchEntries) {
            entry.setPrepDay(entry == prepDay);
        }
    }
}
