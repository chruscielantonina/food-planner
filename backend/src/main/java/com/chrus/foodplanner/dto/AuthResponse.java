package com.chrus.foodplanner.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Data Transfer Object (DTO) representing the response payload upon successful authentication.
 * Encapsulates the generated JWT token to be returned to the client.
 */
@Getter
@AllArgsConstructor
public class AuthResponse {

    /** Signed JWT token that the client sends with requests to secured endpoints. */
    private String token;
}
