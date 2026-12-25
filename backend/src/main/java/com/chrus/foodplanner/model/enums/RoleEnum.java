package com.chrus.foodplanner.model.enums;

/**
 * Represents the role of a user in the application.
 * The role determines which operations the user is allowed to perform.
 */
public enum RoleEnum {

    /** Regular user, who manages their own data. */
    USER,

    /** Administrator, who additionally manages user accounts, tags and the shared ingredient database. */
    ADMIN
}
