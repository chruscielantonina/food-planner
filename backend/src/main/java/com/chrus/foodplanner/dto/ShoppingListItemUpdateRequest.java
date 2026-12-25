package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.Positive;
import lombok.Data;

/**
 * Data Transfer Object (DTO) representing the request payload for a partial update of a shopping list item.
 * Fields that are null are left unchanged.
 */
@Data
public class ShoppingListItemUpdateRequest {

    /** New amount to buy. */
    @Positive(message = "Amount must be positive")
    private Double amount;

    /** New unit of the amount. */
    private String unit;

    /** New name of a custom product. Ignored for items linked to an ingredient. */
    private String customName;

    /** New bought status of the product. */
    private Boolean isBought;
}