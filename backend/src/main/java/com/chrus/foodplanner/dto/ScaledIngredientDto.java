package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.util.UUID;

/**
 * Represents a single recipe ingredient scaled to the recommended number of servings.
 */
@Data
@Builder
public class ScaledIngredientDto {
    private UUID ingredientId;
    private String ingredientName;
    private String ingredientNameEn;
    private double weightG;
}