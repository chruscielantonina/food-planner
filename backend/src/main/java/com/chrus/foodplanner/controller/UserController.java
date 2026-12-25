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
 * REST controller for managing user accounts.
 * Authenticated users can view, update and delete their own account.
 * Administrators can also browse all accounts and delete accounts of other users.
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    /** Service that handles the user account logic. */
    private final UserService userService;

    /**
     * Returns basic information about the currently authenticated user.
     *
     * @param currentUser the currently logged-in user, injected by Spring Security
     * @return a {@link ResponseEntity} containing the user's data as a {@link UserResponse}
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
     * Updates the first name, last name and date of birth of the currently authenticated user.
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

    /**
     * Returns all user accounts sorted by email address. Requires ADMIN privileges.
     *
     * @param currentUser the currently logged-in administrator
     * @return a {@link ResponseEntity} containing a list of {@link UserResponse} objects
     */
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
     * Administrator accounts cannot be deleted.
     *
     * @param currentUser the currently logged-in administrator
     * @param id the UUID of the user to delete
     * @return a {@link ResponseEntity} with status 204 (No Content) upon successful deletion
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteUserByAdmin(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id) {

        userService.deleteUserByAdmin(currentUser, id);
        return ResponseEntity.noContent().build();
    }
}