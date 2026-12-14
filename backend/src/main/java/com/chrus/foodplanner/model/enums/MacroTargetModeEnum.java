package com.chrus.foodplanner.model.enums;

/**
 * Defines how daily macronutrient targets are determined.
 * AUTO uses the default energy split, PERCENT uses a user-defined energy split
 * and GRAMS uses fixed gram values entered by the user.
 */
public enum MacroTargetModeEnum {
    AUTO,
    PERCENT,
    GRAMS
}
