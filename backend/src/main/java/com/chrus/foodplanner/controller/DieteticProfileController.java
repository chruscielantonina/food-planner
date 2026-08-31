package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.DieteticProfileRequest;
import com.chrus.foodplanner.dto.DieteticProfileResponse;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.DieteticProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profile")
@RequiredArgsConstructor
public class DieteticProfileController {

    private final DieteticProfileService dieteticProfileService;

    @PostMapping
    public ResponseEntity<DieteticProfileResponse> create(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody DieteticProfileRequest request) {

        DieteticProfileResponse response = dieteticProfileService.create(currentUser, request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/me")
    public ResponseEntity<DieteticProfileResponse> getMyProfile(
            @AuthenticationPrincipal User currentUser) {

        DieteticProfileResponse response = dieteticProfileService.getMyProfile(currentUser);
        return ResponseEntity.ok(response);
    }

    @PutMapping
    public ResponseEntity<DieteticProfileResponse> update(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody DieteticProfileRequest request) {

        DieteticProfileResponse response = dieteticProfileService.update(currentUser, request);
        return ResponseEntity.ok(response);
    }
}
