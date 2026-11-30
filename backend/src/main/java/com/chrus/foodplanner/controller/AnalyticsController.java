package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.DailyBalanceResponse;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * REST controller exposing daily nutritional balance and vitamin analytics endpoints.
 */
@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    /**
     * Retrieves the daily caloric and macronutrient balance for the specified date
     * (or today if omitted), including eaten/planned totals, targets, and remaining values.
     *
     * @param date        optional date in ISO format (YYYY-MM-DD); defaults to current date
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing {@link DailyBalanceResponse}
     */
    @GetMapping("/daily-balance")
    public ResponseEntity<DailyBalanceResponse> getDailyBalance(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(analyticsService.getDailyBalance(date, currentUser));
    }
}