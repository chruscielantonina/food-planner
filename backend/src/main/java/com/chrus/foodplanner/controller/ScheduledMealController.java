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

@RestController
@RequestMapping("/api/schedule")
@RequiredArgsConstructor
public class ScheduledMealController {

    private final ScheduledMealService scheduledMealService;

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

    @GetMapping("/{id}/ingredients")
    public ResponseEntity<ScheduledMealIngredientsResponse> getIngredients(
            @PathVariable UUID id,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(scheduledMealService.getIngredients(id, currentUser));
    }

    @PostMapping
    public ResponseEntity<ScheduledMealResponse> createScheduledMeal(
            @Valid @RequestBody ScheduledMealRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(scheduledMealService.createScheduledMeal(request, currentUser));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ScheduledMealResponse> updateScheduledMeal(
            @PathVariable UUID id,
            @Valid @RequestBody ScheduledMealUpdateRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(scheduledMealService.updateScheduledMeal(id, request, currentUser));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteScheduledMeal(
            @PathVariable UUID id,
            @AuthenticationPrincipal User currentUser) {
        scheduledMealService.deleteScheduledMeal(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}
