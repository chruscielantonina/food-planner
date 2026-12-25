package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.RoleEnum;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing a user account returned to the client.
 * It contains basic personal data and the role of the user, and never includes the password hash.
 */
@Data
@AllArgsConstructor
public class UserResponse {

    /** Unique identifier of the user. */
    private UUID id;

    /** Email address used to log in. */
    private String email;

    /** First name of the user. */
    private String firstName;

    /** Last name of the user. */
    private String lastName;

    /** Date of birth of the user. */
    private LocalDate dateOfBirth;

    /** Role of the user, which determines their permissions in the application. */
    private RoleEnum role;
}