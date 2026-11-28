package com.chrus.foodplanner.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class PantryResponse {
    private UUID id;
    private LocalDateTime updatedAt;

    private int totalItems;
    private long expiredCount;
    private long expiringSoonCount;

    private List<PantryItemResponse> items;
}
