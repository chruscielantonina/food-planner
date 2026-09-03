package com.chrus.foodplanner.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.UUID;

@Getter
@AllArgsConstructor
public class IngredientResponse {
    private UUID id;
    private String barcode;
    private String name;
    private double calories100g;
    private double protein100g;
    private double fats100g;
    private double carbs100g;
    private double vitaminA100g;
    private double vitaminC100g;
    private double vitaminD100g;
    private double vitaminE100g;
    private double vitaminB12100g;
    private boolean isGlobal;
}