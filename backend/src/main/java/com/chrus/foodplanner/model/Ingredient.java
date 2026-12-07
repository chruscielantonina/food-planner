package com.chrus.foodplanner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity representing a food ingredient available in the shared application database.
 * It stores nutritional values per 100 grams, optional portion/package weights, barcode for scanning,
 * and metadata regarding verification and authorship.
 * It uses a set-null cascade on user deletion to ensure that user accounts can be removed without breaking historical meal records.
 */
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
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private User user;

    @Column(unique = true)
    private String barcode;

    @Column(nullable = false)
    private String name;

    @Column(name = "name_en", length = 100)
    private String nameEn;

    @Column(length = 100)
    private String brand;

    @Column(name = "calories_100g")
    private Double calories100g;

    @Column(name = "protein_100g")
    private Double protein100g;

    @Column(name = "fats_100g")
    private Double fats100g;

    @Column(name = "carbs_100g")
    private Double carbs100g;

    @Column(name = "vitamin_a_mcg_100g")
    private Double vitaminA100g;

    @Column(name = "vitamin_c_mg_100g")
    private Double vitaminC100g;

    @Column(name = "vitamin_d_mcg_100g")
    private Double vitaminD100g;

    @Column(name = "vitamin_e_mg_100g")
    private Double vitaminE100g;

    @Column(name = "vitamin_b12_mcg_100g")
    private Double vitaminB12100g;

    @Column(name = "package_weight_g")
    private Double packageWeightG;

    @Column(name = "serving_weight_g")
    private Double servingWeightG;

    @Column(name = "piece_weight_g")
    private Double pieceWeightG;

    @Column(nullable = false)
    private boolean verified = false;

    @Column(nullable = false)
    private boolean hidden = false;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}