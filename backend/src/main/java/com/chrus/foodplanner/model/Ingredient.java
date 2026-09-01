package com.chrus.foodplanner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.util.UUID;

@Entity
@Table(name = "ingredient")
@Getter @Setter
@NoArgsConstructor
public class Ingredient {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne
    @JoinColumn(name = "user_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @Column(unique = true)
    private String barcode;

    @Column(nullable = false)
    private String name;

    @Column(name = "calories_100g")
    private double calories100g;

    @Column(name = "protein_100g")
    private double protein100g;

    @Column(name = "fats_100g")
    private double fats100g;

    @Column(name = "carbs_100g")
    private double carbs100g;

    @Column(name = "vitamin_a_mcg_100g")
    private double vitaminA100g;

    @Column(name = "vitamin_c_mg_100g")
    private double vitaminC100g;

    @Column(name = "vitamin_d_mcg_100g")
    private double vitaminD100g;

    @Column(name = "vitamin_e_mg_100g")
    private double vitaminE100g;

    @Column(name = "vitamin_b12_mcg_100g")
    private double vitaminB12100g;

    public boolean isGlobal() {
        return user == null;
    }
}
