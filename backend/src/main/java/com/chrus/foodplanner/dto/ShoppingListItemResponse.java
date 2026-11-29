package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.util.UUID;

@Data
@Builder
public class ShoppingListItemResponse {
    private UUID id;
    private UUID ingredientId;
    private String name;
    private boolean isCustom;

    private double amount;
    private String unit;
    private boolean isBought;

    /**
     * Current non-expired quantity of this product already available in the user's pantry
     * (in the same unit), helping the user decide what can be removed or skipped.
     */
    private double inPantryAmount;
}