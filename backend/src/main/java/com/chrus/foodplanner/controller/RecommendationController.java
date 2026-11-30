package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.GeneratedPlanResponse;
import com.chrus.foodplanner.dto.MealPlanGenerateRequest;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.RecommendationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing meal plan generation and intelligent recommendation endpoints.
 */
@RestController
@RequestMapping("/api/recommendations")
@RequiredArgsConstructor
public class RecommendationController {

    private final RecommendationService recommendationService;

    /**
     * Generates a non-persistent meal plan preview for the specified date range,
     * avoiding repetition of the same leading ingredient within any single day.
     *
     * @param request     the validated generation request containing date range and optional meal slots
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing the {@link GeneratedPlanResponse} preview
     */
    @PostMapping("/generate-plan")
    public ResponseEntity<GeneratedPlanResponse> generatePlanPreview(
            @Valid @RequestBody MealPlanGenerateRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(recommendationService.generatePlanPreview(request, currentUser));
    }
}