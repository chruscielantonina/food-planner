package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

/**
 * Data Transfer Object (DTO) representing the result of taking meal ingredients out of the pantry.
 * It tells the client how many ingredients were actually deducted.
 */
@Data
@Builder
public class PantryConsumeResponse {

    /** Number of ingredients taken out of the pantry. */
    private int deductedCount;
}
