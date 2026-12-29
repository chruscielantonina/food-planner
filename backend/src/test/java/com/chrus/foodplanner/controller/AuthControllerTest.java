package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.exception.DuplicateResourceException;
import com.chrus.foodplanner.exception.GlobalExceptionHandler;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web layer tests for {@link AuthController}, verifying registration, login, logout,
 * request validation, and 401/400/409 {@code ProblemDetail} responses via {@link GlobalExceptionHandler}.
 */
@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private UserService userService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(userService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    /**
     * Verifies that POST /api/auth/register returns 200 OK with the registered user's ID.
     */
    @Test
    void shouldRegisterUser_whenRequestIsValid() throws Exception {
        UUID userId = UUID.randomUUID();
        User savedUser = new User();
        savedUser.setId(userId);

        when(userService.register(any())).thenReturn(savedUser);

        String validJson = """
                {
                  "firstName": "Anna",
                  "lastName": "Kowalska",
                  "email": "anna@example.com",
                  "dateOfBirth": "1998-05-12",
                  "password": "Password123!"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validJson))
                .andExpect(status().isOk())
                .andExpect(content().string("User registered with id " + userId));
    }

    /**
     * Verifies that POST /api/auth/register returns 409 Conflict with ProblemDetail
     * when the email address is already in use.
     */
    @Test
    void shouldReturnConflictProblemDetail_whenEmailAlreadyInUse() throws Exception {
        when(userService.register(any()))
                .thenThrow(new DuplicateResourceException("Email already in use"));

        String validJson = """
                {
                  "firstName": "Anna",
                  "lastName": "Kowalska",
                  "email": "taken@example.com",
                  "dateOfBirth": "1998-05-12",
                  "password": "Password123!"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validJson))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflict"))
                .andExpect(jsonPath("$.detail").value("Email already in use"));
    }

    /**
     * Verifies that POST /api/auth/login returns 200 OK with the generated JWT token.
     */
    @Test
    void shouldReturnToken_whenLoginCredentialsAreValid() throws Exception {
        when(userService.login(any())).thenReturn("mock-jwt-token");

        String loginJson = """
                {
                  "email": "anna@example.com",
                  "password": "Password123!"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("mock-jwt-token"));
    }

    /**
     * Verifies that POST /api/auth/login returns 401 Unauthorized with ProblemDetail
     * when credentials are invalid.
     */
    @Test
    void shouldReturnUnauthorizedProblemDetail_whenCredentialsAreInvalid() throws Exception {
        when(userService.login(any()))
                .thenThrow(new BadCredentialsException("Invalid email or password"));

        String loginJson = """
                {
                  "email": "anna@example.com",
                  "password": "wrong-password"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.detail").value("Invalid email or password."));
    }

    /**
     * Verifies that POST /api/auth/logout returns 200 OK with the client-side logout message.
     */
    @Test
    void shouldReturnLogoutMessage() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isOk())
                .andExpect(content().string("Logged out successfully. Please remove the token on the client side."));

        verifyNoInteractions(userService);
    }
}