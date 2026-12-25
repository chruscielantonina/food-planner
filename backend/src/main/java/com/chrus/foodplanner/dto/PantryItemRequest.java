package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing the request payload for adding a product to the pantry.
 * The product is either an ingredient from the database or a custom item with its own name.
 */
@Data
public class PantryItemRequest {

    /** ID of the ingredient. Null for a custom product. */
    private UUID ingredientId;

    /** Name of a custom product. Used only when no ingredient is given. */
    private String customName;

    /** Amount of the product, expressed in {@link #unit}. */
    @Positive(message = "Amount must be positive")
    private double amount;

    /** Unit of the amount. Defaults to grams. */
    private String unit;

    /** Optional expiration date of the product. */
    private LocalDate expirationDate;
}
