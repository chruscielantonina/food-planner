package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/**
 * Data Transfer Object (DTO) representing the request payload for new user registration.
 * Enforces strict validation rules on personal details, email format, and password
 * strength to ensure data integrity before creating a new account.
 */
@Getter
@Setter
public class RegisterRequest {

    /** First name of the user. */
    @NotBlank(message = "First name is required")
    private String firstName;

    /** Last name of the user. */
    @NotBlank(message = "Last name is required")
    private String lastName;

    /** Email address used to log in. It must not belong to an existing account. */
    @NotBlank(message = "Email is required")
    @Email(
            regexp = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$",
            message = "Please provide a valid email address"
    )
    private String email;

    /** Date of birth of the user. It must be in the past. */
    @NotNull(message = "Date of birth is required")
    @Past(message = "Date of birth must be in the past")
    private LocalDate dateOfBirth;

    /** Plain text password. It is hashed before being saved. */
    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters long")
    @Pattern(
            regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&._\\-#]).+$",
            message = "Password must contain at least one uppercase letter, one lowercase letter, one digit, and one special character (@$!%*?&._-#)"
    )
    private String password;
}