package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.time.LocalDate;

@Data
public class PantryItemUpdateRequest {
    @Positive(message = "Amount must be positive")
    private Double amount;

    private String unit;
    private String customName;
    private LocalDate expirationDate;
    private Boolean clearExpirationDate;
}
