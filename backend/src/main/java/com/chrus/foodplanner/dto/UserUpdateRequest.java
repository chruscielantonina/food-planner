package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/**
 * Data Transfer Object (DTO) representing the request payload for updating the user's own account.
 * All fields are required, and the email address and password cannot be changed this way.
 */
@Getter @Setter
public class UserUpdateRequest {

    /** New first name of the user. */
    @NotBlank(message = "First name is required")
    private String firstName;

    /** New last name of the user. */
    @NotBlank(message = "Last name is required")
    private String lastName;

    /** New date of birth of the user. It must be in the past. */
    @NotNull(message = "Date of birth is required")
    @Past(message = "Date of birth must be in the past")
    private LocalDate dateOfBirth;
}
