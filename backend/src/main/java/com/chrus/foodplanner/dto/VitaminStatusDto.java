package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

/**
 * Represents intake metrics, RWS realization percentage, and deficiency status
 * for a single tracked vitamin over a day or date range.
 * Planned and eaten meals are evaluated separately.
 */
@Data
@Builder
public class VitaminStatusDto {

    /** Technical code of the vitamin, for example VITAMIN_A. */
    private String code;

    /** Polish name of the vitamin. */
    private String name;

    /** Unit of the amounts: mg or mcg. */
    private String unit;

    /** Daily reference intake target (from DieteticProfile or fallback RWS). */
    private double dailyTarget;

    /** Cumulative target across the analyzed period (dailyTarget * totalDays). */
    private double periodTarget;

    /**
     * Total vitamin amount across all planned meals in the period. Entries added directly in the diary are left out.
     */
    private double plannedTotal;

    /** Total vitamin amount across meals marked as eaten (isEaten = true). */
    private double eatenTotal;

    /** Average daily vitamin intake from planned meals. */
    private double plannedDailyAverage;

    /** Average daily vitamin intake from eaten meals. */
    private double eatenDailyAverage;

    /** Realization of RWS based on planned meals (%). */
    private double plannedRwsPercent;

    /** Realization of RWS based on eaten meals (%). */
    private double eatenRwsPercent;

    /** True when plannedRwsPercent falls below the deficiency threshold (80%). */
    private boolean plannedDeficient;

    /** True when eatenRwsPercent falls below the deficiency threshold (80%). */
    private boolean eatenDeficient;

    /** Status classification for planned meals: DEFICIENT, OPTIMAL, or HIGH. */
    private String plannedStatus;

    /** Status classification for eaten meals: DEFICIENT, OPTIMAL, or HIGH. */
    private String eatenStatus;
}