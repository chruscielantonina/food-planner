package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.ScheduledMealIngredientsResponse;
import com.chrus.foodplanner.dto.ScheduledMealRequest;
import com.chrus.foodplanner.dto.ScheduledMealResponse;
import com.chrus.foodplanner.dto.ScheduledMealUpdateRequest;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.ScheduledMealService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * REST controller exposing endpoints for managing the authenticated user's meal schedule.
 * Handles viewing, adding, editing and deleting entries, which can contain a meal or a standalone ingredient.
 * The same entries are used by the calendar and the diary, so moving a meal to the diary is also done here.
 */
@RestController
@RequestMapping("/api/schedule")
@RequiredArgsConstructor
public class ScheduledMealController {

    /** Service that handles the meal schedule logic. */
    private final ScheduledMealService scheduledMealService;

    /**
     * Retrieves schedule entries for a single day or a date range.
     * The range is used only when both {@code from} and {@code to} are given. Otherwise a single day is returned.
     *
     * @param date        optional date in ISO format (YYYY-MM-DD); defaults to today
     * @param from        optional first day of the range (inclusive)
     * @param to          optional last day of the range (inclusive)
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK with a list of {@link ScheduledMealResponse} objects
     */
    @GetMapping
    public ResponseEntity<List<ScheduledMealResponse>> getSchedule(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal User currentUser) {

        if (from != null && to != null) {
            return ResponseEntity.ok(scheduledMealService.getScheduleForRange(from, to, currentUser));
        }

        LocalDate targetDate = date != null ? date : LocalDate.now();
        return ResponseEntity.ok(scheduledMealService.getScheduleForDate(targetDate, currentUser));
    }

    /**
     * Retrieves the ingredients used by a scheduled meal together with the original recipe of that meal.
     *
     * @param id          the unique identifier of the schedule entry
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing the {@link ScheduledMealIngredientsResponse}
     */
    @GetMapping("/{id}/ingredients")
    public ResponseEntity<ScheduledMealIngredientsResponse> getIngredients(
            @PathVariable UUID id,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(scheduledMealService.getIngredients(id, currentUser));
    }

    /**
     * Adds a meal or a standalone ingredient to the schedule, either as a planned entry or directly in the diary.
     *
     * @param request     the validated DTO with the meal or ingredient, date, type of meal and number of servings
     * @param currentUser the currently authenticated user
     * @return HTTP 201 Created containing the new {@link ScheduledMealResponse}
     */
    @PostMapping
    public ResponseEntity<ScheduledMealResponse> createScheduledMeal(
            @Valid @RequestBody ScheduledMealRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(scheduledMealService.createScheduledMeal(request, currentUser));
    }

    /**
     * Partially updates a schedule entry, for example its servings, date, ingredients or the meal itself.
     * It is also used to move an entry to the diary or back to the calendar.
     *
     * @param id          the unique identifier of the schedule entry to update
     * @param request     the validated DTO containing the fields to modify
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing the updated {@link ScheduledMealResponse}
     */
    @PatchMapping("/{id}")
    public ResponseEntity<ScheduledMealResponse> updateScheduledMeal(
            @PathVariable UUID id,
            @Valid @RequestBody ScheduledMealUpdateRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(scheduledMealService.updateScheduledMeal(id, request, currentUser));
    }

    /**
     * Deletes a schedule entry. Its servings return to the meal prep batch
     * and the products taken for it return to the pantry.
     *
     * @param id          the unique identifier of the schedule entry to delete
     * @param currentUser the currently authenticated user
     * @return HTTP 204 No Content upon successful deletion
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteScheduledMeal(
            @PathVariable UUID id,
            @AuthenticationPrincipal User currentUser) {
        scheduledMealService.deleteScheduledMeal(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}
