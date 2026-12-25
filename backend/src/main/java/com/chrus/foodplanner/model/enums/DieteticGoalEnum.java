package com.chrus.foodplanner.model.enums;

/**
 * Represents the dietary goal selected by a user.
 * The goal changes the calculated daily calorie requirement and affects the choice of meals in generated plans.
 */
public enum DieteticGoalEnum {

    /** Weight loss, the calorie requirement is lowered by 300 kcal. */
    LOSE_WEIGHT,

    /** Maintaining the current weight, the calorie requirement is not changed. */
    MAINTAIN,

    /** Weight gain, the calorie requirement is raised by 300 kcal. */
    GAIN_WEIGHT
}
