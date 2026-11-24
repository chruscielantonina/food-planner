package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.MealPrepAssignRequest;
import com.chrus.foodplanner.dto.MealPrepBatchResponse;
import com.chrus.foodplanner.dto.MealPrepRequest;
import com.chrus.foodplanner.dto.ScheduledMealResponse;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.MealPrepService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/meal-prep")
@RequiredArgsConstructor
public class MealPrepController {

    private final MealPrepService mealPrepService;

    @PostMapping
    public ResponseEntity<MealPrepBatchResponse> createBatch(
            @Valid @RequestBody MealPrepRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mealPrepService.createBatch(request, currentUser));
    }

    @GetMapping
    public ResponseEntity<List<MealPrepBatchResponse>> getAllBatches(
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(mealPrepService.getAllBatches(currentUser));
    }

    @GetMapping("/active")
    public ResponseEntity<List<MealPrepBatchResponse>> getActiveBatches(
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(mealPrepService.getActiveBatches(currentUser));
    }

    @PostMapping("/{batchId}/assign")
    public ResponseEntity<ScheduledMealResponse> assignFromBatch(
            @PathVariable UUID batchId,
            @Valid @RequestBody MealPrepAssignRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mealPrepService.assignFromBatch(batchId, request, currentUser));
    }

    @DeleteMapping("/{batchId}")
    public ResponseEntity<Void> deleteBatch(
            @PathVariable UUID batchId,
            @RequestParam(defaultValue = "false") boolean deleteScheduledMeals,
            @AuthenticationPrincipal User currentUser) {
        mealPrepService.deleteBatch(batchId, deleteScheduledMeals, currentUser);
        return ResponseEntity.noContent().build();
    }
}