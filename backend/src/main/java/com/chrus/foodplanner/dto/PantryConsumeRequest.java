package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;
import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing the request payload for taking the ingredients of diary meals out of the
 * pantry. Ingredients listed in {@code skipped} stay in the pantry.
 */
@Data
public class PantryConsumeRequest {

    /** IDs of the diary entries whose ingredients should be taken out of the pantry. */
    @NotEmpty(message = "Provide at least one scheduled meal")
    private List<UUID> scheduledMealIds;

    /** Optional list of ingredients that the user decided to keep in the pantry. */
    private List<Skipped> skipped;

    /** An ingredient of a specific entry that should not be taken out of the pantry. */
    @Data
    public static class Skipped {

        /** ID of the diary entry that contains the ingredient. */
        private UUID scheduledMealId;

        /** ID of the ingredient to keep. */
        private UUID ingredientId;
    }
}
