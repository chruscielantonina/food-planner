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

@RestController
@RequestMapping("/api/pantry/consumption")
@RequiredArgsConstructor
public class PantryConsumptionController {

    private final PantryConsumptionService pantryConsumptionService;

    @PostMapping("/preview")
    public ResponseEntity<PantryConsumptionPreviewResponse> preview(
            @RequestBody PantryConsumptionPreviewRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(pantryConsumptionService.preview(request, currentUser));
    }

    @PostMapping
    public ResponseEntity<PantryConsumeResponse> consume(
            @Valid @RequestBody PantryConsumeRequest request,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(pantryConsumptionService.consume(request, currentUser));
    }
}
