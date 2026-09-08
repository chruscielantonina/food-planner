package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.IngredientRequest;
import com.chrus.foodplanner.dto.IngredientResponse;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.IngredientService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/ingredients")
@RequiredArgsConstructor
public class IngredientController {

    private final IngredientService ingredientService;

    @PostMapping
    public ResponseEntity<IngredientResponse> create(@AuthenticationPrincipal User currentUser,
                                                     @Valid @RequestBody IngredientRequest request) {
        return ResponseEntity.ok(ingredientService.create(currentUser, request));
    }

    @GetMapping
    public ResponseEntity<List<IngredientResponse>> getVisibleIngredients(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(ingredientService.getVisibleIngredients(currentUser));
    }

    @GetMapping("/search")
    public ResponseEntity<List<IngredientResponse>> search(
            @RequestParam String name) {

        return ResponseEntity.ok(ingredientService.searchByName(name));
    }

    @GetMapping("/{id}")
    public ResponseEntity<IngredientResponse> getById(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id) {

        return ResponseEntity.ok(ingredientService.getById(currentUser, id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<IngredientResponse> update(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody IngredientRequest request) {

        return ResponseEntity.ok(ingredientService.update(currentUser, id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id) {

        ingredientService.delete(currentUser, id);
        return ResponseEntity.noContent().build();
    }
}
