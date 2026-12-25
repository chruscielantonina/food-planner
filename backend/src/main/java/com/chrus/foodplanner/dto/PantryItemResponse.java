package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing a single pantry product returned to the client.
 * Besides the stored data, it contains the number of days until expiration and a status calculated for the current day.
 */
@Data
@Builder
public class PantryItemResponse {

    /** Unique identifier of the pantry item. */
    private UUID id;

    /** ID of the ingredient. Null for a custom product. */
    private UUID ingredientId;

    /** Main name of the ingredient, or the name of a custom product. */
    private String name;

    /** English ingredient name; null for custom (non-catalog) products. */
    private String nameEn;

    /** True when the product is not linked to an ingredient from the database. */
    private boolean isCustom;

    /** Available amount of the product, expressed in {@link #unit}. */
    private double amount;

    /** Unit of the amount, for example grams or pieces. */
    private String unit;

    /** Expiration date of the product. Null when it was not set. */
    private LocalDate expirationDate;

    /** Number of days until expiration, negative for expired products. Null when no date was set. */
    private Long daysUntilExpiration;

    /** Expiration status: EXPIRED, EXPIRING_SOON (within 3 days), FRESH or NO_EXPIRATION. */
    private String expirationStatus;
}