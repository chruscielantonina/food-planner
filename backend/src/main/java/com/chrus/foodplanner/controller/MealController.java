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

@RestController
@RequestMapping("/api/meals")
@RequiredArgsConstructor
public class MealController {

    private final MealService mealService;

    @GetMapping
    public ResponseEntity<List<MealResponse>> getAllAvailableMeals(
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(mealService.getAllMeals(currentUser));
    }

    @PostMapping
    public ResponseEntity<MealResponse> createMeal(
            @RequestBody @Valid MealRequest request,
            @AuthenticationPrincipal User currentUser) {

        MealResponse createdMeal = mealService.createMeal(request, currentUser);
        return ResponseEntity.ok(createdMeal);
    }

    @PutMapping("/{id}")
    public ResponseEntity<MealResponse> updateMeal(
            @PathVariable java.util.UUID id,
            @RequestBody @Valid MealRequest request,
            @AuthenticationPrincipal User currentUser) {

        MealResponse updatedMeal = mealService.updateMeal(id, request, currentUser);
        return ResponseEntity.ok(updatedMeal);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMeal(
            @PathVariable java.util.UUID id,
            @AuthenticationPrincipal User currentUser) {

        mealService.deleteMeal(id, currentUser);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/publish")
    public ResponseEntity<MealResponse> publishMeal(
            @PathVariable java.util.UUID id,
            @AuthenticationPrincipal User currentUser) {

        MealResponse publishedMeal = mealService.publishMeal(id, currentUser);
        return ResponseEntity.ok(publishedMeal);
    }

    @GetMapping("/search")
    public ResponseEntity<List<MealResponse>> searchMealsByName(
            @RequestParam String name,
            @AuthenticationPrincipal User currentUser) {

        return ResponseEntity.ok(mealService.searchMealsByName(name, currentUser));
    }

    @GetMapping("/filter")
    public ResponseEntity<List<MealResponse>> filterMeals(
            @RequestParam(required = false) List<java.util.UUID> tagIds,
            @RequestParam(required = false, defaultValue = "false") boolean filterExclusions,
            @AuthenticationPrincipal User currentUser) {

        return ResponseEntity.ok(mealService.filterMeals(tagIds, filterExclusions, currentUser));
    }

    @PostMapping("/{id}/clone")
    public ResponseEntity<MealResponse> cloneMeal(
            @PathVariable java.util.UUID id,
            @AuthenticationPrincipal User currentUser) {

        MealResponse clonedMeal = mealService.cloneMeal(id, currentUser);
        return ResponseEntity.ok(clonedMeal);
    }

    @PostMapping("/{id}/favorite")
    public ResponseEntity<MealResponse> addFavorite(
            @PathVariable java.util.UUID id,
            @AuthenticationPrincipal User currentUser) {

        return ResponseEntity.ok(mealService.addFavorite(id, currentUser));
    }

    @DeleteMapping("/{id}/favorite")
    public ResponseEntity<MealResponse> removeFavorite(
            @PathVariable java.util.UUID id,
            @AuthenticationPrincipal User currentUser) {

        return ResponseEntity.ok(mealService.removeFavorite(id, currentUser));
    }
}
