package com.chrus.foodplanner.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
public class TransferToPantryRequest {

    private LocalDate defaultExpirationDate;
    private List<ItemExpiration> itemExpirations;

    @Data
    public static class ItemExpiration {
        private UUID itemId;
        private LocalDate expirationDate;
    }
}