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
@Getter @Setter
public class LoginRequest {

    @NotBlank(message = "Email is required")
    @Email(message = "Please provide a valid email address")
    private String email;

    @NotBlank(message = "Password is required")
    private String password;
}
