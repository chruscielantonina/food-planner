package com.chrus.foodplanner.model.enums;

/**
 * Defines the group of meals from which plans and recommendations are generated.
 * The user selects it before generating a plan or recommending a single meal.
 */
public enum MealSourceEnum {

    /** All meals available to the user: their own and public ones. */
    ALL,

    /** Only meals created by the user. */
    OWN,

    /** Only meals marked by the user as favorites. */
    FAVORITES,

    /** Meals created by the user and those marked as favorites. */
    OWN_AND_FAVORITES
}