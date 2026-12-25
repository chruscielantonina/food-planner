package com.chrus.foodplanner.model.enums;

/**
 * Represents the number of trainings per week declared by a user.
 * It is stored in the dietetic profile for information only and does not affect the calculated targets.
 */
public enum TrainingQuantityEnum {

    /** No trainings. */
    NONE,

    /** One or two trainings per week. */
    ONE_TO_TWO,

    /** Three or four trainings per week. */
    THREE_TO_FOUR,

    /** Five or more trainings per week. */
    FIVE_PLUS
}
