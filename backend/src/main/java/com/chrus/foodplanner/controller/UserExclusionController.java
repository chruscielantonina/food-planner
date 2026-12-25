package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.UserExclusionRequest;
import com.chrus.foodplanner.dto.UserExclusionResponse;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.UserExclusionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST controller for managing the dietary exclusions of the authenticated user.
 * An exclusion refers to a single ingredient or tag that should not appear in recommended meals.
 * Users can view, add and delete only their own exclusions.
 */
@RestController
@RequestMapping("/api/exclusions")
@RequiredArgsConstructor
public class UserExclusionController {

    /** Service that handles the dietary exclusion logic. */
    private final UserExclusionService userExclusionService;

    /**
     * Retrieves all dietary exclusions of the currently authenticated user.
     *
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK with a list of {@link UserExclusionResponse} objects
     */
    @GetMapping
    public ResponseEntity<List<UserExclusionResponse>> getMyExclusions(
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(userExclusionService.getAllMyExclusions(currentUser));
    }

    /**
     * Adds a new exclusion for either an ingredient or a tag.
     *
     * @param currentUser the currently authenticated user
     * @param request     the DTO containing the ID of the excluded ingredient or tag
     * @return HTTP 200 OK containing the created {@link UserExclusionResponse}
     */
    @PostMapping
    public ResponseEntity<UserExclusionResponse> create(
            @AuthenticationPrincipal User currentUser,
            @RequestBody UserExclusionRequest request) {
        return ResponseEntity.ok(userExclusionService.create(currentUser, request));
    }

    /**
     * Deletes one of the user's exclusions.
     *
     * @param currentUser the currently authenticated user
     * @param id          the unique identifier of the exclusion to delete
     * @return HTTP 204 No Content upon successful deletion
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id) {
        userExclusionService.delete(currentUser, id);
        return ResponseEntity.noContent().build();
    }
}
