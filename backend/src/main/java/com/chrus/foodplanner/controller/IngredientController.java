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
 * REST controller for managing food ingredients.
 * Provides endpoints to create, read, update, and delete ingredients,
 * respecting user permissions and global vs private visibility.
 */
@RestController
@RequestMapping("/api/ingredients")
@RequiredArgsConstructor
public class IngredientController {

    private final IngredientService ingredientService;

    /**
     * Creates a new ingredient.
     *
     * @param currentUser the currently authenticated user
     * @param request the details of the ingredient to be created
     * @return a {@link ResponseEntity} containing the created {@link IngredientResponse}
     */
    @PostMapping
    public ResponseEntity<IngredientResponse> create(@AuthenticationPrincipal User currentUser,
                                                     @Valid @RequestBody IngredientRequest request) {
        return ResponseEntity.ok(ingredientService.create(currentUser, request));
    }

    /**
     * Gets all ingredients that are visible to the currently authenticated user.
     * This includes both global ingredients and the user's private ingredients.
     *
     * @param currentUser the currently authenticated user
     * @return a {@link ResponseEntity} containing a list of visible {@link IngredientResponse} objects
     */
    @GetMapping
    public ResponseEntity<List<IngredientResponse>> getVisibleIngredients(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(ingredientService.getVisibleIngredients(currentUser));
    }

    /**
     * Searches for ingredients by their name.
     *
     * @param name the text to search for within ingredient names
     * @return a {@link ResponseEntity} containing a list of matching {@link IngredientResponse} objects
     */
    @GetMapping("/search")
    public ResponseEntity<List<IngredientResponse>> search(
            @RequestParam String name) {

        return ResponseEntity.ok(ingredientService.searchByName(name));
    }

    /**
     * Gets a specific ingredient by its unique identifier.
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
     * Updates an existing ingredient.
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
     * Deletes a specific ingredient.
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
}
