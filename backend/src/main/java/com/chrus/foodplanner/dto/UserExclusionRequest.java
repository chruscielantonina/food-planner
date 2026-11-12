package com.chrus.foodplanner.dto;

import lombok.Data;

import java.util.UUID;

@Data
public class UserExclusionRequest {
    private UUID ingredientId;
    private UUID tagId;
}
