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

/**
 * REST controller for managing meal prep, that is, meals cooked once for several servings. A cooked batch can be
 * divided between different days in the calendar, and some servings can be intended for other people. Servings
 * that have not been assigned yet stay in the batch and can be planned later.
 */
@RestController
@RequestMapping("/api/meal-prep")
@RequiredArgsConstructor
public class MealPrepController {

    /** Service that handles the meal prep logic. */
    private final MealPrepService mealPrepService;

    /**
     * Creates a new batch and adds the selected servings to the schedule.
     *
     * @param request     the validated DTO with the meal, cooking date, total servings and planned schedule slots
     * @param currentUser the currently authenticated user
     * @return HTTP 201 Created containing the new {@link MealPrepBatchResponse}
     */
    @PostMapping
    public ResponseEntity<MealPrepBatchResponse> createBatch(
            @Valid @RequestBody MealPrepRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mealPrepService.createBatch(request, currentUser));
    }

    /**
     * Retrieves all batches of the currently authenticated user, with the latest cooking date first.
     *
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK with a list of {@link MealPrepBatchResponse} objects
     */
    @GetMapping
    public ResponseEntity<List<MealPrepBatchResponse>> getAllBatches(
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(mealPrepService.getAllBatches(currentUser));
    }

    /**
     * Retrieves the batches that still have servings left to assign, with the latest cooking date first.
     *
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK with a list of active {@link MealPrepBatchResponse} objects
     */
    @GetMapping("/active")
    public ResponseEntity<List<MealPrepBatchResponse>> getActiveBatches(
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(mealPrepService.getActiveBatches(currentUser));
    }

    /**
     * Assigns some of the remaining servings of a batch to a selected day and type of meal.
     *
     * @param batchId     the unique identifier of the batch
     * @param request     the validated DTO with the date, type of meal and number of servings
     * @param currentUser the currently authenticated user
     * @return HTTP 201 Created containing the new {@link ScheduledMealResponse}
     */
    @PostMapping("/{batchId}/assign")
    public ResponseEntity<ScheduledMealResponse> assignFromBatch(
            @PathVariable UUID batchId,
            @Valid @RequestBody MealPrepAssignRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mealPrepService.assignFromBatch(batchId, request, currentUser));
    }

    /**
     * Deletes a batch. The schedule entries linked to it are either deleted as well or kept as regular entries.
     *
     * @param batchId              the unique identifier of the batch to delete
     * @param deleteScheduledMeals true to also delete the linked schedule entries; defaults to false
     * @param currentUser          the currently authenticated user
     * @return HTTP 204 No Content upon successful deletion
     */
    @DeleteMapping("/{batchId}")
    public ResponseEntity<Void> deleteBatch(
            @PathVariable UUID batchId,
            @RequestParam(defaultValue = "false") boolean deleteScheduledMeals,
            @AuthenticationPrincipal User currentUser) {
        mealPrepService.deleteBatch(batchId, deleteScheduledMeals, currentUser);
        return ResponseEntity.noContent().build();
    }
}