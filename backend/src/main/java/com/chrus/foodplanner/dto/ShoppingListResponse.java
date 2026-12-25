package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing a shopping list returned to the client.
 * It contains the details of the list, all its products and counters showing the shopping progress.
 */
@Data
@Builder
public class ShoppingListResponse {

    /** Unique identifier of the list. */
    private UUID id;

    /** Name of the list. */
    private String name;

    /** Start of the date range. Null for a list without dates. */
    private LocalDate dateFrom;

    /** End of the date range. Null for a list without dates. */
    private LocalDate dateTo;

    /** Date and time when the list was created. */
    private LocalDateTime createdAt;

    /** Number of all products on the list. */
    private int totalItems;

    /** Number of products marked as bought. */
    private long boughtItems;

    /** Products on the list. */
    private List<ShoppingListItemResponse> items;
}