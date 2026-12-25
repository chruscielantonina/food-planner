package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.PantryItemRequest;
import com.chrus.foodplanner.dto.PantryItemResponse;
import com.chrus.foodplanner.dto.PantryItemUpdateRequest;
import com.chrus.foodplanner.dto.PantryResponse;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.PantryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

import java.util.List;
import java.util.UUID;

/**
 * REST controller exposing endpoints for managing the authenticated user's home pantry.
 * Handles viewing inventory, tracking items nearing expiration, and performing CRUD operations
 * on individual pantry items. All operations are scoped to the currently authenticated user.
 */
@RestController
@RequestMapping("/api/pantry")
@RequiredArgsConstructor
public class PantryController {

    /** Service that handles the pantry logic. */
    private final PantryService pantryService;

    /**
     * Retrieves the full pantry inventory for the currently authenticated user,
     * including items sorted by expiration date and summary freshness counters.
     *
     * @param currentUser the currently authenticated user injected from the security context
     * @return HTTP 200 OK containing the {@link PantryResponse}
     */
    @GetMapping
    public ResponseEntity<PantryResponse> getPantry(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(pantryService.getPantry(currentUser));
    }

    /**
     * Retrieves pantry items that are already expired or will expire within
     * the specified lookahead window (defaults to 3 days).
     *
     * @param days        optional number of days from today to check for expiring products
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK with a list of {@link PantryItemResponse} objects nearing or past expiration
     */
    @GetMapping("/expiring")
    public ResponseEntity<List<PantryItemResponse>> getExpiringItems(
            @RequestParam(defaultValue = "3") int days,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(pantryService.getExpiringItems(days, currentUser));
    }

    /**
     * Adds a new item to the user's pantry or increments the quantity of an existing matching item.
     * Validates the incoming payload before delegating to {@link PantryService}.
     *
     * @param request     the validated DTO containing item details, quantity, and optional expiration date
     * @param currentUser the currently authenticated user
     * @return HTTP 201 Created containing the created or updated {@link PantryItemResponse}
     */
    @PostMapping("/items")
    public ResponseEntity<PantryItemResponse> addItem(
            @Valid @RequestBody PantryItemRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(pantryService.addItem(request, currentUser));
    }

    /**
     * Partially updates an existing pantry item (such as its quantity, unit, or expiration date).
     *
     * @param itemId      the unique identifier of the pantry item to update
     * @param request     the validated DTO containing the fields to modify
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing the updated {@link PantryItemResponse}
     */
    @PatchMapping("/items/{itemId}")
    public ResponseEntity<PantryItemResponse> updateItem(
            @PathVariable UUID itemId,
            @Valid @RequestBody PantryItemUpdateRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(pantryService.updateItem(itemId, request, currentUser));
    }

    /**
     * Permanently deletes a specific item from the user's pantry.
     *
     * @param itemId      the unique identifier of the pantry item to remove
     * @param currentUser the currently authenticated user
     * @return HTTP 204 No Content upon successful deletion
     */
    @DeleteMapping("/items/{itemId}")
    public ResponseEntity<Void> deleteItem(
            @PathVariable UUID itemId,
            @AuthenticationPrincipal User currentUser) {
        pantryService.deleteItem(itemId, currentUser);
        return ResponseEntity.noContent().build();
    }

    /**
     * Permanently deletes all expired items from the authenticated user's pantry.
     *
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing a JSON object with the number of removed items ({@code deletedCount})
     */
    @DeleteMapping("/items/expired")
    public ResponseEntity<Object> deleteExpiredItems(@AuthenticationPrincipal User currentUser) {
        int deletedCount = pantryService.deleteExpiredItems(currentUser);
        return ResponseEntity.ok(Map.of("deletedCount", deletedCount));
    }
}