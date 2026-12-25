package com.chrus.foodplanner.model.enums;

/**
 * Represents the physical activity level of a user.
 * Each level corresponds to a physical activity level (PAL) value, by which the basal metabolic rate
 * is multiplied when the daily calorie requirement is calculated.
 */
public enum ActivityLevelEnum {

    /** Sedentary lifestyle (PAL 1.4). */
    SEDENTARY,

    /** Light activity (PAL 1.6). */
    LIGHT,

    /** Moderate activity (PAL 1.75). */
    MODERATE,

    /** High activity (PAL 2.0). */
    HIGH,

    /** Very high activity (PAL 2.2). */
    VERY_HIGH
}
