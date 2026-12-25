package com.chrus.foodplanner.model.enums;

/**
 * Defines how daily macronutrient targets are determined.
 * The user can keep the default energy split or replace it with their own values.
 */
public enum MacroTargetModeEnum {

    /** Default energy split: 20% protein, 30% fats and 50% carbohydrates. */
    AUTO,

    /** Energy split in percent defined by the user. */
    PERCENT,

    /** Fixed gram values entered by the user. */
    GRAMS
}
