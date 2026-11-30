package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * Response DTO summarizing vitamin intake, RWS coverage, and detected deficiencies
 * across a single day or multi-day schedule range.
 */
@Data
@Builder
public class VitaminAnalyticsResponse {
    private LocalDate dateFrom;
    private LocalDate dateTo;
    private int totalDays;
    private boolean profileConfigured;
    private double deficiencyThresholdPercent;

    /** Detailed breakdown for each tracked vitamin (A, C, D, E, B12). */
    private List<VitaminStatusDto> vitamins;

    /** Names of vitamins below the RWS deficiency threshold based on eaten meals. */
    private List<String> eatenDeficiencies;

    /** Names of vitamins below the RWS deficiency threshold based on all planned meals. */
    private List<String> plannedDeficiencies;
}