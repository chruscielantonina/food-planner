package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.*;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.RecommendationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing meal plan generation, plan application, and single-meal recommendation endpoints.
 * The generated plan is only a preview, so nothing is saved until the user approves it.
 * All recommendations take into account the dietetic profile, exclusions and pantry of the authenticated user.
 */
@RestController
@RequestMapping("/api/recommendations")
@RequiredArgsConstructor
public class RecommendationController {

    /** Service that generates meal plans and recommendations. */
    private final RecommendationService recommendationService;

    /**
     * Generates a non-persistent meal plan preview for the specified date range,
     * applying user exclusions, dietetic targets, Zero Waste pantry scoring,
     * and daily leading-ingredient uniqueness.
     *
     * @param request     the validated generation request containing date range and optional tuning parameters
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing the {@link GeneratedPlanResponse} preview
     */
    @PostMapping("/generate-plan")
    public ResponseEntity<GeneratedPlanResponse> generatePlanPreview(
            @Valid @RequestBody MealPlanGenerateRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(recommendationService.generatePlanPreview(request, currentUser));
    }

    /**
     * Approves and persists a generated meal plan into the user's schedule.
     *
     * @param request     the validated list of planned meal slots and overwrite preference
     * @param currentUser the currently authenticated user
     * @return HTTP 201 Created containing {@link ApplyMealPlanResponse} with saved/replaced/skipped counts
     */
    @PostMapping("/apply-plan")
    public ResponseEntity<ApplyMealPlanResponse> applyGeneratedPlan(
            @Valid @RequestBody ApplyMealPlanRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(recommendationService.applyGeneratedPlan(request, currentUser));
    }

    /**
     * Recommends top-ranked meals for a single day slot or as replacements for an existing
     * scheduled meal, dynamically adapting to remaining daily calories and home pantry stock.
     *
     * @param request     the validated single-meal recommendation request
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing {@link SingleMealRecommendationResponse}
     */
    @PostMapping("/single-meal")
    public ResponseEntity<SingleMealRecommendationResponse> recommendSingleMeal(
            @Valid @RequestBody SingleMealRecommendationRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(recommendationService.recommendSingleMeal(request, currentUser));
    }
}