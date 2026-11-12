package com.chrus.foodplanner.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.UUID;

@Data
@AllArgsConstructor
public class UserExclusionResponse {
    private UUID id;
    private UUID userId;
    private IngredientResponse ingredientResponse;
    private TagResponse tagResponse;
}
