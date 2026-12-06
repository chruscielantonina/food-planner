package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.UserResponse;
import com.chrus.foodplanner.dto.UserUpdateRequest;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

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
     * @return a simple string containing the user's data
     */
    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(new UserResponse(
                currentUser.getId(),
                currentUser.getEmail(),
                currentUser.getFirstName(),
                currentUser.getLastName(),
                currentUser.getDateOfBirth(),
                currentUser.getRole()
        ));
    }

    /**
     * Updates the profile details of the currently authenticated user.
     * Requires all fields to be provided.
     *
     * @param currentUser the currently logged-in user
     * @param request the details to be updated
     * @return a {@link ResponseEntity} with a success message
     */
    @PutMapping("/me")
    public ResponseEntity<String> updateMe(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody UserUpdateRequest request) {

        userService.updateAccount(currentUser, request);
        return ResponseEntity.ok("Account updated successfully.");
    }

    @GetMapping
    public ResponseEntity<List<UserResponse>> getAllUsers(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(userService.getAllUsers(currentUser));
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

    /**
     * Deletes a specific user by their ID. Requires ADMIN privileges.
     *
     * @param currentUser the currently logged-in user
     * @param id the UUID of the user to delete
     * @return a {@link ResponseEntity} with a success message
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteUserByAdmin(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id) {

        userService.deleteUserByAdmin(currentUser, id);
        return ResponseEntity.noContent().build();
    }
}