package com.chrus.foodplanner.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "ingredient")
@Getter @Setter
@NoArgsConstructor
public class Ingredient {

    @Id
    @GeneratedValue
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
    private double vitaminB12_100g;
}
