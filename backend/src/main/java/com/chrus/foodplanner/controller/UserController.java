package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for managing the currently authenticated user's account.
 * Provides endpoints for retrieving user details and account deletion.
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /**
     * Returns basic information about the currently authenticated user.
     *
     * @param currentUser the currently logged-in user, injected by Spring Security
     * @return a simple string containing the user's email and ID
     */
    @GetMapping("/me")
    public String me(@AuthenticationPrincipal User currentUser) {
        return "Logged in as: " + currentUser.getEmail() + " (id: " + currentUser.getId() + ")";
    }

    /**
     * Deletes the account of the currently authenticated user from the system.
     *
     * @param currentUser the currently logged-in user, injected by Spring Security
     * @return a {@link ResponseEntity} with status 204 (No Content) upon successful deletion
     */
    @DeleteMapping("/me")
    public ResponseEntity<Void> deleteMe(@AuthenticationPrincipal User currentUser) {
        userService.deleteCurrentUser(currentUser);
        return ResponseEntity.noContent().build();
    }
}