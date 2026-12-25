package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * Response DTO summarizing vitamin intake, RWS coverage, and detected deficiencies
 * across a single day or multi-day schedule range.
 * The results are given separately for planned and eaten meals.
 */
@Data
@Builder
public class VitaminAnalyticsResponse {

    /** First day of the analyzed range. */
    private LocalDate dateFrom;

    /** Last day of the analyzed range. */
    private LocalDate dateTo;

    /** Number of days in the analyzed range. */
    private int totalDays;

    /** True when the vitamin targets come from the user's dietetic profile, false when default values are used. */
    private boolean profileConfigured;

    /** RWS percentage below which a vitamin is treated as deficient. */
    private double deficiencyThresholdPercent;

    /** Detailed breakdown for each tracked vitamin (A, C, D, E, B12). */
    private List<VitaminStatusDto> vitamins;

    /** Names of vitamins below the RWS deficiency threshold based on eaten meals. */
    private List<String> eatenDeficiencies;

    /** Names of vitamins below the RWS deficiency threshold based on all planned meals. */
    private List<String> plannedDeficiencies;
}