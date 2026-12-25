package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * Request body for creating an empty shopping list manually, without generating it from the meal plan.
 * All fields are optional: without dates the list has no date range, and a blank name falls back
 * to a default name (built from the date range, or from today's date for an undated list).
 */
@Data
public class ShoppingListCreateRequest {

    /** Optional name of the list. */
    @Size(max = 100, message = "Shopping list name cannot exceed 100 characters")
    private String name;

    /** Optional start of the date range. */
    private LocalDate dateFrom;

    /** Optional end of the date range. */
    private LocalDate dateTo;
}
