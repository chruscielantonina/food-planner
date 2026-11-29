package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class ShoppingListResponse {
    private UUID id;
    private String name;
    private LocalDate dateFrom;
    private LocalDate dateTo;
    private LocalDateTime createdAt;

    private int totalItems;
    private long boughtItems;

    private List<ShoppingListItemResponse> items;
}