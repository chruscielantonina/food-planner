package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.MealRequest;
import com.chrus.foodplanner.dto.MealResponse;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.MealService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for managing meals and their recipes. Provides endpoints to browse, search, filter, create,
 * update and delete meals, as well as to share them with other users. Users can also create their own variants of
 * existing meals and mark meals as favorites.
 */
@RestController
@RequestMapping("/api/meals")
@RequiredArgsConstructor
public class MealController {

    /** Service that handles the meal logic and permission checks. */
    private final MealService mealService;

    /**
     * Retrieves all meals available to the currently authenticated user.
     *
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK with a list of {@link MealResponse} objects
     */
    @GetMapping
    public ResponseEntity<List<MealResponse>> getAllAvailableMeals(
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(mealService.getAllMeals(currentUser));
    }

    /**
     * Creates a new meal owned by the currently authenticated user.
     * Meals created by administrators are public, and meals created by other users are private.
     *
     * @param request     the validated DTO with the meal details, ingredients, tags and recipe steps
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing the created {@link MealResponse}
     */
    @PostMapping
    public ResponseEntity<MealResponse> createMeal(
            @RequestBody @Valid MealRequest request,
            @AuthenticationPrincipal User currentUser) {

        MealResponse createdMeal = mealService.createMeal(request, currentUser);
        return ResponseEntity.ok(createdMeal);
    }

    /**
     * Updates an existing meal. Only its owner or an administrator can do this.
     *
     * @param id          the unique identifier of the meal to update
     * @param request     the validated DTO with the new meal data
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing the updated {@link MealResponse}
     */
    @PutMapping("/{id}")
    public ResponseEntity<MealResponse> updateMeal(
            @PathVariable java.util.UUID id,
            @RequestBody @Valid MealRequest request,
            @AuthenticationPrincipal User currentUser) {

        MealResponse updatedMeal = mealService.updateMeal(id, request, currentUser);
        return ResponseEntity.ok(updatedMeal);
    }

    /**
     * Deletes a meal. Only its owner or an administrator can do this.
     * Variants of the deleted meal are kept as regular meals.
     *
     * @param id          the unique identifier of the meal to delete
     * @param currentUser the currently authenticated user
     * @return HTTP 204 No Content upon successful deletion
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMeal(
            @PathVariable java.util.UUID id,
            @AuthenticationPrincipal User currentUser) {

        mealService.deleteMeal(id, currentUser);
        return ResponseEntity.noContent().build();
    }

    /**
     * Shares a private meal to the global database, making it visible to all users. Only its owner can do this.
     *
     * @param id          the unique identifier of the meal to share
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing the shared {@link MealResponse}
     */
    @PatchMapping("/{id}/publish")
    public ResponseEntity<MealResponse> publishMeal(
            @PathVariable java.util.UUID id,
            @AuthenticationPrincipal User currentUser) {

        MealResponse publishedMeal = mealService.publishMeal(id, currentUser);
        return ResponseEntity.ok(publishedMeal);
    }

    /**
     * Searches available meals by name.
     *
     * @param name        the text to search for within meal names
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK with a list of matching {@link MealResponse} objects
     */
    @GetMapping("/search")
    public ResponseEntity<List<MealResponse>> searchMealsByName(
            @RequestParam String name,
            @AuthenticationPrincipal User currentUser) {

        return ResponseEntity.ok(mealService.searchMealsByName(name, currentUser));
    }

    /**
     * Filters available meals by tags and, optionally, by the user's dietary exclusions.
     *
     * @param tagIds           optional tag IDs; a meal must have all of them to be returned
     * @param filterExclusions true to leave out meals that contain excluded ingredients or tags
     * @param currentUser      the currently authenticated user
     * @return HTTP 200 OK with a list of matching {@link MealResponse} objects
     */
    @GetMapping("/filter")
    public ResponseEntity<List<MealResponse>> filterMeals(
            @RequestParam(required = false) List<java.util.UUID> tagIds,
            @RequestParam(required = false, defaultValue = "false") boolean filterExclusions,
            @AuthenticationPrincipal User currentUser) {

        return ResponseEntity.ok(mealService.filterMeals(tagIds, filterExclusions, currentUser));
    }

    /**
     * Creates a private variant of an existing meal, which the user can then modify.
     * Only public meals and the user's own meals can be used as a base.
     *
     * @param id          the unique identifier of the base meal
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing the created {@link MealResponse}
     */
    @PostMapping("/{id}/clone")
    public ResponseEntity<MealResponse> cloneMeal(
            @PathVariable java.util.UUID id,
            @AuthenticationPrincipal User currentUser) {

        MealResponse clonedMeal = mealService.cloneMeal(id, currentUser);
        return ResponseEntity.ok(clonedMeal);
    }

    /**
     * Adds a meal to the user's favorites.
     *
     * @param id          the unique identifier of the meal to add to favorites
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing the {@link MealResponse} marked as a favorite
     */
    @PostMapping("/{id}/favorite")
    public ResponseEntity<MealResponse> addFavorite(
            @PathVariable java.util.UUID id,
            @AuthenticationPrincipal User currentUser) {

        return ResponseEntity.ok(mealService.addFavorite(id, currentUser));
    }

    /**
     * Removes a meal from the user's favorites.
     *
     * @param id          the unique identifier of the meal to remove from favorites
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing the {@link MealResponse} no longer marked as a favorite
     */
    @DeleteMapping("/{id}/favorite")
    public ResponseEntity<MealResponse> removeFavorite(
            @PathVariable java.util.UUID id,
            @AuthenticationPrincipal User currentUser) {

        return ResponseEntity.ok(mealService.removeFavorite(id, currentUser));
    }
}
