package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing the whole pantry of a user.
 * It contains the list of products together with counters of expired products and those that expire soon.
 */
@Data
@Builder
public class PantryResponse {

    /** Unique identifier of the pantry. */
    private UUID id;

    /** Date and time of the last change to the pantry contents. */
    private LocalDateTime updatedAt;

    /** Number of all products in the pantry. */
    private int totalItems;

    /** Number of products that are already expired. */
    private long expiredCount;

    /** Number of products that expire within the next 3 days. */
    private long expiringSoonCount;

    /** Products stored in the pantry. */
    private List<PantryItemResponse> items;
}
