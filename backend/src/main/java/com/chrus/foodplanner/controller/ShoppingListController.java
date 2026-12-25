package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.*;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.ShoppingListService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST controller exposing endpoints for generating and managing user shopping lists.
 * Supports automatic plan-based generation with portion scaling, pantry stock deduction,
 * manual item additions and quantity edits, and transferring purchased items into the pantry.
 */
@RestController
@RequestMapping("/api/shopping-lists")
@RequiredArgsConstructor
public class ShoppingListController {

    /** Service that handles the shopping list logic. */
    private final ShoppingListService shoppingListService;

    /**
     * Generates a new shopping list from the user's scheduled meal plan for the specified date range.
     *
     * @param request     the validated generation request containing {@code dateFrom}, {@code dateTo},
     *                    and optional {@code subtractPantry} flag
     * @param currentUser the currently authenticated user
     * @return HTTP 201 Created containing the newly generated {@link ShoppingListResponse}
     */
    @PostMapping("/generate")
    public ResponseEntity<ShoppingListResponse> generateShoppingList(
            @Valid @RequestBody ShoppingListGenerateRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(shoppingListService.generateShoppingList(request, currentUser));
    }

    /**
     * Creates a new, empty shopping list that the user fills in manually (no meal plan generation).
     *
     * @param request     the validated creation request with an optional name and optional date range
     * @param currentUser the currently authenticated user
     * @return HTTP 201 Created containing the newly created, empty {@link ShoppingListResponse}
     */
    @PostMapping
    public ResponseEntity<ShoppingListResponse> createShoppingList(
            @Valid @RequestBody ShoppingListCreateRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(shoppingListService.createShoppingList(request, currentUser));
    }

    /**
     * Retrieves all shopping lists belonging to the authenticated user, sorted newest first.
     *
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing a list of {@link ShoppingListResponse} objects
     */
    @GetMapping
    public ResponseEntity<List<ShoppingListResponse>> getUserShoppingLists(
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(shoppingListService.getUserShoppingLists(currentUser));
    }

    /**
     * Retrieves a specific shopping list by its ID.
     *
     * @param listId      the unique identifier of the shopping list
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing the {@link ShoppingListResponse}
     */
    @GetMapping("/{listId}")
    public ResponseEntity<ShoppingListResponse> getShoppingList(
            @PathVariable UUID listId,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(shoppingListService.getShoppingList(listId, currentUser));
    }

    /**
     * Permanently deletes a shopping list and all of its items.
     *
     * @param listId      the unique identifier of the shopping list to delete
     * @param currentUser the currently authenticated user
     * @return HTTP 204 No Content upon successful deletion
     */
    @DeleteMapping("/{listId}")
    public ResponseEntity<Void> deleteShoppingList(
            @PathVariable UUID listId,
            @AuthenticationPrincipal User currentUser) {
        shoppingListService.deleteShoppingList(listId, currentUser);
        return ResponseEntity.noContent().build();
    }

    /**
     * Adds an extra item (either a database ingredient or a custom non-diet product) to a shopping list.
     *
     * @param listId      the unique identifier of the target shopping list
     * @param request     the validated DTO containing item details and quantity
     * @param currentUser the currently authenticated user
     * @return HTTP 201 Created containing the created or updated {@link ShoppingListItemResponse}
     */
    @PostMapping("/{listId}/items")
    public ResponseEntity<ShoppingListItemResponse> addItem(
            @PathVariable UUID listId,
            @Valid @RequestBody ShoppingListItemRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(shoppingListService.addItem(listId, request, currentUser));
    }

    /**
     * Partially updates a shopping list item (quantity, unit, custom name, or bought checkbox state).
     *
     * @param listId      the unique identifier of the parent shopping list
     * @param itemId      the unique identifier of the item to update
     * @param request     the validated DTO with fields to modify
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing the updated {@link ShoppingListItemResponse}
     */
    @PatchMapping("/{listId}/items/{itemId}")
    public ResponseEntity<ShoppingListItemResponse> updateItem(
            @PathVariable UUID listId,
            @PathVariable UUID itemId,
            @Valid @RequestBody ShoppingListItemUpdateRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(shoppingListService.updateItem(listId, itemId, request, currentUser));
    }

    /**
     * Removes a single item from the shopping list.
     *
     * @param listId      the unique identifier of the parent shopping list
     * @param itemId      the unique identifier of the item to remove
     * @param currentUser the currently authenticated user
     * @return HTTP 204 No Content upon successful deletion
     */
    @DeleteMapping("/{listId}/items/{itemId}")
    public ResponseEntity<Void> deleteItem(
            @PathVariable UUID listId,
            @PathVariable UUID itemId,
            @AuthenticationPrincipal User currentUser) {
        shoppingListService.deleteItem(listId, itemId, currentUser);
        return ResponseEntity.noContent().build();
    }

    /**
     * Subtracts current non-expired home pantry stock from unbought items on the shopping list,
     * removing fully covered items and reducing partially covered quantities.
     *
     * @param listId      the unique identifier of the shopping list to synchronize with the pantry
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing the updated {@link ShoppingListResponse}
     */
    @PostMapping("/{listId}/deduct-pantry")
    public ResponseEntity<ShoppingListResponse> deductPantryItems(
            @PathVariable UUID listId,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(shoppingListService.deductPantryItems(listId, currentUser));
    }

    /**
     * Transfers all items marked as bought ({@code isBought = true}) from the shopping list
     * into the user's home pantry and removes them from the list.
     *
     * @param listId      the unique identifier of the shopping list
     * @param request     optional request body containing default or per-item expiration dates
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing a {@link TransferToPantryResponse} summary
     */
    @PostMapping("/{listId}/transfer-to-pantry")
    public ResponseEntity<TransferToPantryResponse> transferBoughtToPantry(
            @PathVariable UUID listId,
            @RequestBody(required = false) TransferToPantryRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(shoppingListService.transferBoughtToPantry(listId, request, currentUser));
    }

    /**
     * Updates the name of an existing shopping list.
     *
     * @param listId      the unique identifier of the shopping list to rename
     * @param request     the validated DTO containing the new list name
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing the updated {@link ShoppingListResponse}
     */
    @PatchMapping("/{listId}")
    public ResponseEntity<ShoppingListResponse> updateShoppingList(
            @PathVariable UUID listId,
            @Valid @RequestBody ShoppingListUpdateRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(shoppingListService.updateShoppingList(listId, request, currentUser));
    }
}