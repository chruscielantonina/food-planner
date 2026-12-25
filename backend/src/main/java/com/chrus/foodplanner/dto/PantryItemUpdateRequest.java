package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.time.LocalDate;

/**
 * Data Transfer Object (DTO) representing the request payload for a partial update of a pantry product.
 * Fields that are null are left unchanged.
 */
@Data
public class PantryItemUpdateRequest {

    /** New amount of the product. */
    @Positive(message = "Amount must be positive")
    private Double amount;

    /** New unit of the amount. */
    private String unit;

    /** New name of a custom product. Ignored for items linked to an ingredient. */
    private String customName;

    /** New expiration date of the product. */
    private LocalDate expirationDate;

    /** When true, the expiration date is removed. Needed because a null expirationDate means "leave unchanged". */
    private Boolean clearExpirationDate;
}
