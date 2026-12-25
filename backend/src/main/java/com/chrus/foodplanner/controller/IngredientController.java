package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.IngredientRequest;
import com.chrus.foodplanner.dto.IngredientResponse;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.IngredientService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST controller for managing food ingredients in the shared community database.
 * Provides endpoints to create, browse, search, update and delete ingredients.
 * Administrators can additionally verify ingredients and restore the hidden ones.
 */
@RestController
@RequestMapping("/api/ingredients")
@RequiredArgsConstructor
public class IngredientController {

    /** Service that handles the ingredient logic and permission checks. */
    private final IngredientService ingredientService;

    /**
     * Creates a new ingredient. Ingredients added by administrators are verified automatically.
     *
     * @param currentUser the currently authenticated user
     * @param request the details of the ingredient to be created
     * @return a {@link ResponseEntity} containing the created {@link IngredientResponse}
     */
    @PostMapping
    public ResponseEntity<IngredientResponse> create(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody IngredientRequest request) {
        return ResponseEntity.ok(ingredientService.create(currentUser, request));
    }

    /**
     * Gets all visible ingredients in the shared database.
     * It excludes hidden records and prioritizes verified entries.
     *
     * @return a {@link ResponseEntity} containing a list of visible {@link IngredientResponse} objects
     */
    @GetMapping
    public ResponseEntity<List<IngredientResponse>> getIngredients() {
        return ResponseEntity.ok(ingredientService.getIngredients());
    }

    /**
     * Gets all hidden ingredients. Available to administrators only.
     *
     * @param currentUser the currently authenticated administrator
     * @return a {@link ResponseEntity} containing a list of hidden {@link IngredientResponse} objects
     */
    @GetMapping("/hidden")
    public ResponseEntity<List<IngredientResponse>> getHiddenIngredients(
            @AuthenticationPrincipal User currentUser) {

        return ResponseEntity.ok(ingredientService.getHiddenIngredients(currentUser));
    }

    /**
     * Searches visible ingredients by Polish name, English name, brand or barcode.
     * Verified ingredients are listed first.
     *
     * @param name the text to search for
     * @return a {@link ResponseEntity} containing a list of matching {@link IngredientResponse} objects
     */
    @GetMapping("/search")
    public ResponseEntity<List<IngredientResponse>> search(
            @RequestParam String name) {

        return ResponseEntity.ok(ingredientService.searchByName(name));
    }

    /**
     * Gets a specific ingredient by its unique identifier.
     * A hidden ingredient is available only to its author and administrators.
     *
     * @param currentUser the currently authenticated user requesting access
     * @param id the unique identifier of the ingredient
     * @return a {@link ResponseEntity} containing the requested {@link IngredientResponse}
     */
    @GetMapping("/{id}")
    public ResponseEntity<IngredientResponse> getById(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id) {

        return ResponseEntity.ok(ingredientService.getById(currentUser, id));
    }

    /**
     * Updates an existing ingredient. Verified ingredients can be edited only by administrators.
     *
     * @param currentUser the currently authenticated user attempting the update
     * @param id the unique identifier of the ingredient to update
     * @param request the new ingredient data
     * @return a {@link ResponseEntity} containing the updated {@link IngredientResponse}
     */
    @PutMapping("/{id}")
    public ResponseEntity<IngredientResponse> update(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody IngredientRequest request) {

        return ResponseEntity.ok(ingredientService.update(currentUser, id, request));
    }

    /**
     * Soft-deletes an ingredient by hiding it from users. Regular users can delete only their own
     * unverified ingredients, while administrators can delete any ingredient.
     *
     * @param currentUser the currently authenticated user attempting the deletion
     * @param id the unique identifier of the ingredient to delete
     * @return a {@link ResponseEntity} with status 204 (No Content) if successful
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id) {

        ingredientService.delete(currentUser, id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Verifies a specific ingredient, which protects it from being edited by regular users.
     * Available to administrators only.
     *
     * @param currentUser the currently authenticated administrator
     * @param id the unique identifier of the ingredient to verify
     * @return a {@link ResponseEntity} containing the verified {@link IngredientResponse}
     */
    @PatchMapping("/{id}/verify")
    public ResponseEntity<IngredientResponse> verify(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id) {

        return ResponseEntity.ok(ingredientService.verify(currentUser, id));
    }

    /**
     * Restores a hidden ingredient, making it visible to all users again. Available to administrators only.
     *
     * @param currentUser the currently authenticated administrator
     * @param id the unique identifier of the ingredient to restore
     * @return a {@link ResponseEntity} containing the restored {@link IngredientResponse}
     */
    @PatchMapping("/{id}/restore")
    public ResponseEntity<IngredientResponse> restore(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id) {

        return ResponseEntity.ok(ingredientService.restore(currentUser, id));
    }

}
