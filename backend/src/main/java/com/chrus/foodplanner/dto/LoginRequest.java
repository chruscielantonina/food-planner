package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

/**
 * Data Transfer Object (DTO) representing the request payload for user authentication.
 * Encapsulates the login credentials and enforces basic validation rules,
 * ensuring that the email and password meet the required format before processing.
 */
@Getter
@Setter
public class LoginRequest {

    /** Email address of the account. */
    @NotBlank(message = "Email is required")
    @Email(
            regexp = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$",
            message = "Please provide a valid email address"
    )
    private String email;

    /** Plain text password, compared with the stored hash. */
    @NotBlank(message = "Password is required")
    private String password;
}