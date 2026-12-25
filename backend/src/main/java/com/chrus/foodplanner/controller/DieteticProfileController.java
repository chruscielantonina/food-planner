package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.DieteticProfileRequest;
import com.chrus.foodplanner.dto.DieteticProfileResponse;
import com.chrus.foodplanner.dto.NutritionTargetsRequest;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.DieteticProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for managing the dietetic profiles of authenticated users.
 * Provides endpoints to create, retrieve, and update personal dietary goals and metrics,
 * and to override or restore the calculated nutrition targets.
 */
@RestController
@RequestMapping("/api/profile")
@RequiredArgsConstructor
public class DieteticProfileController {

    /** Service that handles the dietetic profile logic and target calculations. */
    private final DieteticProfileService dieteticProfileService;

    /**
     * Creates a new dietetic profile for the currently authenticated user.
     *
     * @param currentUser the user creating the profile, injected securely via JWT
     * @param request the profile details provided by the user
     * @return a {@link ResponseEntity} containing the created {@link DieteticProfileResponse}
     */
    @PostMapping
    public ResponseEntity<DieteticProfileResponse> create(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody DieteticProfileRequest request) {

        DieteticProfileResponse response = dieteticProfileService.create(currentUser, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Gets the dietetic profile of the currently authenticated user.
     *
     * @param currentUser the currently logged-in user
     * @return a {@link ResponseEntity} containing the user's {@link DieteticProfileResponse},
     *         or status 404 (Not Found) if the profile could not be retrieved
     */
    @GetMapping("/me")
    public ResponseEntity<DieteticProfileResponse> getMyProfile(@AuthenticationPrincipal User currentUser) {
        try {
            return ResponseEntity.ok(dieteticProfileService.getMyProfile(currentUser));
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Updates the existing dietetic profile for the currently authenticated user.
     *
     * @param currentUser the currently logged-in user modifying their profile
     * @param request the new profile data to be applied
     * @return a {@link ResponseEntity} containing the updated {@link DieteticProfileResponse}
     */
    @PutMapping
    public ResponseEntity<DieteticProfileResponse> update(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody DieteticProfileRequest request) {

        DieteticProfileResponse response = dieteticProfileService.update(currentUser, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Overrides the calculated calorie and macronutrient targets of the currently authenticated user.
     *
     * @param currentUser the currently logged-in user
     * @param request the custom calorie value and macronutrient targets (in grams or as an energy split)
     * @return a {@link ResponseEntity} containing the updated {@link DieteticProfileResponse}
     */
    @PutMapping("/targets")
    public ResponseEntity<DieteticProfileResponse> updateTargets(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody NutritionTargetsRequest request) {

        return ResponseEntity.ok(dieteticProfileService.updateTargets(currentUser, request));
    }

    /**
     * Removes the user's custom targets and restores the automatically calculated values.
     *
     * @param currentUser the currently logged-in user
     * @return a {@link ResponseEntity} containing the updated {@link DieteticProfileResponse}
     */
    @DeleteMapping("/targets")
    public ResponseEntity<DieteticProfileResponse> resetTargets(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(dieteticProfileService.resetTargets(currentUser));
    }
}
