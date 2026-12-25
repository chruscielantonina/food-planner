package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing a single product on a shopping list returned to the client.
 * Besides the amount to buy, it shows how much of the product is already available in the pantry.
 */
@Data
@Builder
public class ShoppingListItemResponse {

    /** Unique identifier of the list item. */
    private UUID id;

    /** ID of the ingredient. Null for a custom product. */
    private UUID ingredientId;

    /** Main name of the ingredient, or the name of a custom product. */
    private String name;

    /** English ingredient name; null for custom (non-catalog) products. */
    private String nameEn;

    /** True when the product is not linked to an ingredient from the database. */
    private boolean isCustom;

    /** Amount to buy, expressed in {@link #unit}. */
    private double amount;

    /** Unit of the amount, for example grams or pieces. */
    private String unit;

    /** True when the user marked the product as bought. */
    private boolean isBought;

    /**
     * Current non-expired quantity of this product already available in the user's pantry
     * (converted to the unit of this item), helping the user decide what can be removed or skipped.
     */
    private double inPantryAmount;

    /**
     * Part of {@link #inPantryAmount} that has already been subtracted from {@link #amount}
     * (during generation or by "deduct pantry"), so the frontend does not suggest subtracting it again.
     */
    private double pantryDeductedAmount;
}