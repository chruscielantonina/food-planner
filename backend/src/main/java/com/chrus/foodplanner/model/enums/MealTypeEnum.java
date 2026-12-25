package com.chrus.foodplanner.model.enums;

/**
 * Represents the type of a meal during the day.
 * It is used to assign entries in the meal schedule and to divide the daily calorie target between meals.
 * The values are listed in the order in which the meals are eaten.
 */
public enum MealTypeEnum {

    /** Breakfast. */
    BREAKFAST,

    /** Second breakfast, eaten between breakfast and lunch. */
    SECOND_BREAKFAST,

    /** Lunch, the main meal of the day. */
    LUNCH,

    /** Snack, eaten between lunch and dinner. */
    SNACK,

    /** Dinner, the last meal of the day. */
    DINNER
}
