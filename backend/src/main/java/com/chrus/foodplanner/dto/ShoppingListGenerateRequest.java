package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

/**
 * Data Transfer Object (DTO) representing the request payload for generating a shopping list from the meal schedule.
 * The list contains the ingredients of meals planned in the given date range.
 */
@Data
public class ShoppingListGenerateRequest {

    /** Optional name of the list. When blank, a name is created from the date range. */
    private String name;

    /** First day of the range (inclusive). */
    @NotNull(message = "dateFrom is required")
    private LocalDate dateFrom;

    /** Last day of the range (inclusive). */
    @NotNull(message = "dateTo is required")
    private LocalDate dateTo;

    /**
     * When true (default), non-expired pantry stock is automatically subtracted from the generated
     * shopping list. Units that can be expressed in grams are converted.
     */
    private Boolean subtractPantry = true;
}