package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.AuthResponse;
import com.chrus.foodplanner.dto.LoginRequest;
import com.chrus.foodplanner.dto.RegisterRequest;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller responsible for handling authentication endpoints. Provides APIs for user registration, login
 * and logout. After a successful login the client receives a JWT token, which must be sent with every request to
 * secured endpoints.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    /** Service that handles registration and login. */
    private final UserService userService;

    /**
     * Registers a new user in the system.
     *
     * @param request the registration details provided by the user
     * @return a {@link ResponseEntity} containing a success message with the new user's ID
     */
    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
        User user = userService.register(request);
        return ResponseEntity.ok().body("User registered with id " + user.getId());
    }

    /**
     * Authenticates a user and generates a JWT token.
     *
     * @param request the login credentials (email and password)
     * @return a {@link ResponseEntity} containing the generated {@link AuthResponse} with the token
     */
    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        String token = userService.login(request);
        return ResponseEntity.ok(new AuthResponse(token));
    }

    /**
     * Logs out the user.
     * In a stateless JWT architecture, the actual logout must be handled by the client
     * (e.g., by removing the token from local storage).
     *
     * @return a {@link ResponseEntity} with a success message
     */
    @PostMapping("/logout")
    public ResponseEntity<?> logout() {
        return ResponseEntity.ok("Logged out successfully. Please remove the token on the client side.");
    }
}
