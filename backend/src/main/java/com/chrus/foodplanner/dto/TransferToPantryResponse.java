package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class TransferToPantryResponse {
    private int transferredCount;
    private List<PantryItemResponse> transferredItems;
}