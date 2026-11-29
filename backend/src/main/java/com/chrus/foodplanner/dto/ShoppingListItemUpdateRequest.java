package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class ShoppingListItemUpdateRequest {

    @Positive(message = "Amount must be positive")
    private Double amount;

    private String unit;
    private String customName;
    private Boolean isBought;
}