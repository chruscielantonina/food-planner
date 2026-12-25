package com.chrus.foodplanner.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing the request payload for moving bought products from a shopping list to
 * the pantry. It allows the user to set expiration dates, either one for all products or separately for each of
 * them.
 */
@Data
public class TransferToPantryRequest {

    /** Optional expiration date used for products without their own date. */
    private LocalDate defaultExpirationDate;

    /** Optional expiration dates of individual products. */
    private List<ItemExpiration> itemExpirations;

    /** Expiration date of a single product from the shopping list. */
    @Data
    public static class ItemExpiration {

        /** ID of the shopping list item. */
        private UUID itemId;

        /** Expiration date of the product. Null means that it has no date. */
        private LocalDate expirationDate;
    }
}