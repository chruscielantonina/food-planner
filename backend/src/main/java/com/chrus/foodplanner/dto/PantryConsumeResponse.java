package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PantryConsumeResponse {
    /** Number of ingredients taken out of the pantry */
    private int deductedCount;
}
