package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Data Transfer Object (DTO) representing the result of moving bought products to the pantry.
 * It contains the number of moved products and their pantry records.
 */
@Data
@Builder
public class TransferToPantryResponse {

    /** Number of products moved to the pantry. */
    private int transferredCount;

    /** Pantry items that were created or updated. */
    private List<PantryItemResponse> transferredItems;
}