package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.UserExclusionRequest;
import com.chrus.foodplanner.dto.UserExclusionResponse;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.UserExclusionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/exclusions")
@RequiredArgsConstructor
public class UserExclusionController {

    private final UserExclusionService userExclusionService;

    @GetMapping
    public ResponseEntity<List<UserExclusionResponse>> getMyExclusions(
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(userExclusionService.getAllMyExclusions(currentUser));
    }

    @PostMapping
    public ResponseEntity<UserExclusionResponse> create(
            @AuthenticationPrincipal User currentUser,
            @RequestBody UserExclusionRequest request) {
        return ResponseEntity.ok(userExclusionService.create(currentUser, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id) {
        userExclusionService.delete(currentUser, id);
        return ResponseEntity.noContent().build();
    }
}
