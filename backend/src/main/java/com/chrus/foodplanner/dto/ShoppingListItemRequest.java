package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.util.UUID;

@Data
public class ShoppingListItemRequest {
    private UUID ingredientId;
    private String customName;

    @Positive(message = "Amount must be positive")
    private double amount;

    private String unit;
}