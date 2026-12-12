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
    /** English ingredient name; null for custom (non-catalog) products. */
    private String nameEn;
    private boolean isCustom;

    private double amount;
    private String unit;
    private boolean isBought;

    /**
     * Current non-expired quantity of this product already available in the user's pantry
     * (in the same unit), helping the user decide what can be removed or skipped.
     */
    private double inPantryAmount;

    /**
     * Part of {@link #inPantryAmount} that has already been subtracted from {@link #amount}
     * (during generation or by "deduct pantry"), so the frontend does not suggest subtracting it again.
     */
    private double pantryDeductedAmount;
}