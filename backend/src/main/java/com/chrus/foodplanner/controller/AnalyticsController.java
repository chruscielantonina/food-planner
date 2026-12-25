package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.DailyBalanceResponse;
import com.chrus.foodplanner.dto.PeriodSummaryResponse;
import com.chrus.foodplanner.dto.VitaminAnalyticsResponse;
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
 * REST controller exposing daily nutritional balance, vitamin analytics, and period summary endpoints. All values
 * are calculated from the entries in the user's meal schedule and compared with the targets from the dietetic
 * profile. The endpoints only read data and never change the schedule.
 */
@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    /** Service that calculates the nutritional statistics. */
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

    /**
     * Retrieves cumulative vitamin intake (A, C, D, E, B12), daily averages, RWS realization
     * percentages, and deficiency flags for a single day or date range.
     *
     * @param dateFrom    optional start date (YYYY-MM-DD); defaults to {@code dateTo}, or to today if both are omitted
     * @param dateTo      optional end date (YYYY-MM-DD); defaults to {@code dateFrom} for single-day analysis
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing {@link VitaminAnalyticsResponse}
     */
    @GetMapping("/vitamins")
    public ResponseEntity<VitaminAnalyticsResponse> getVitaminAnalytics(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(analyticsService.getVitaminAnalytics(dateFrom, dateTo, currentUser));
    }

    /**
     * Retrieves a period summary containing average daily calories, macronutrients, vitamin RWS
     * coverage, deficiency alerts, and a day-by-day breakdown for the selected date range.
     * Defaults to the last 7 days ending today when both dates are omitted.
     *
     * @param dateFrom    optional start date (YYYY-MM-DD)
     * @param dateTo      optional end date (YYYY-MM-DD)
     * @param currentUser the currently authenticated user
     * @return HTTP 200 OK containing {@link PeriodSummaryResponse}
     */
    @GetMapping("/period-summary")
    public ResponseEntity<PeriodSummaryResponse> getPeriodSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(analyticsService.getPeriodSummary(dateFrom, dateTo, currentUser));
    }
}