package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.PantryConsumeRequest;
import com.chrus.foodplanner.dto.PantryConsumeResponse;
import com.chrus.foodplanner.dto.PantryConsumptionPreviewRequest;
import com.chrus.foodplanner.dto.PantryConsumptionPreviewResponse;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.PantryConsumptionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for taking the ingredients of eaten meals out of the user's pantry. The client first requests a
 * preview of the products that would be used up and then confirms which of them to subtract. The subtracted
 * amounts are recorded, so they can be returned to the pantry when a meal leaves the diary.
 */
@RestController
@RequestMapping("/api/pantry/consumption")
@RequiredArgsConstructor
public class PantryConsumptionController {

    /** Service that calculates and saves the pantry deductions. */
    private final PantryConsumptionService pantryConsumptionService;

    /**
     * Lists the pantry products that the given meals would use up, without changing the pantry.
     *
     * @param request     saved schedule entries, or one entry about to be added in the diary
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing the {@link PantryConsumptionPreviewResponse} grouped by meal
     */
    @PostMapping("/preview")
    public ResponseEntity<PantryConsumptionPreviewResponse> preview(
            @RequestBody PantryConsumptionPreviewRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(pantryConsumptionService.preview(request, currentUser));
    }

    /**
     * Takes the ingredients of the given diary entries out of the pantry.
     * Entries that were already taken out of the pantry are skipped.
     *
     * @param request     the validated DTO with the diary entries and the ingredients to leave in the pantry
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing the {@link PantryConsumeResponse} with the number of deducted ingredients
     */
    @PostMapping
    public ResponseEntity<PantryConsumeResponse> consume(
            @Valid @RequestBody PantryConsumeRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(pantryConsumptionService.consume(request, currentUser));
    }
}
