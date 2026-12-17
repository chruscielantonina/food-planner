package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;
import java.util.UUID;

/**
 * Takes the ingredients of meals in the diary out of the pantry.
 * Ingredients listed in {@code skipped} stay in the pantry.
 */
@Data
public class PantryConsumeRequest {

    @NotEmpty(message = "Provide at least one scheduled meal")
    private List<UUID> scheduledMealIds;

    private List<Skipped> skipped;

    @Data
    public static class Skipped {
        private UUID scheduledMealId;
        private UUID ingredientId;
    }
}
