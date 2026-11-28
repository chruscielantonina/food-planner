package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
public class PantryItemResponse {
    private UUID id;
    private UUID ingredientId;
    private String name;
    private boolean isCustom;

    private double amount;
    private String unit;

    private LocalDate expirationDate;
    private Long daysUntilExpiration;
    private String expirationStatus;
}
