package com.chrus.foodplanner.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.UUID;

@Data
@AllArgsConstructor
public class UserExclusionResponse {
    private UUID id;
    private UUID userId;

    private UUID ingredientId;
    private String ingredientName;

    private UUID tagId;
    private String tagName;
}
