package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class ShoppingListGenerateRequest {

    private String name;

    @NotNull(message = "dateFrom is required")
    private LocalDate dateFrom;

    @NotNull(message = "dateTo is required")
    private LocalDate dateTo;

    /**
     * When true (default), non-expired pantry stock in matching units is automatically
     * subtracted from the generated shopping list.
     */
    private Boolean subtractPantry = true;
}