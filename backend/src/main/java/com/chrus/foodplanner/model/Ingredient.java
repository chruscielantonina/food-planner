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
 * Entity representing a food ingredient available in the shared application database. It stores nutritional values
 * per 100 grams, optional package, serving and piece weights, a barcode, and information about verification and
 * authorship. When the author's account is deleted, the ingredient stays in the database without an author, so
 * meals that use it are not affected.
 */
@Entity
@Table(name = "ingredient")
@Getter @Setter
@NoArgsConstructor
public class Ingredient {

    /** Unique identifier of the ingredient, generated automatically. */
    @Id
    @GeneratedValue
    private UUID id;

    /** User who added the ingredient. Null when it has no author or the author's account was deleted. */
    @ManyToOne
    @JoinColumn(name = "user_id")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private User user;

    /** Optional product barcode, unique across all ingredients. */
    @Column(unique = true)
    private String barcode;

    /** Main name of the ingredient, usually in Polish. */
    @Column(nullable = false)
    private String name;

    /** Optional English name shown when the UI language is English. */
    @Column(name = "name_en", length = 100)
    private String nameEn;

    /** Optional brand or manufacturer of the product. */
    @Column(length = 100)
    private String brand;

    /** Energy value in kcal per 100 g. */
    @Column(name = "calories_100g")
    private Double calories100g;

    /** Protein content in grams per 100 g. */
    @Column(name = "protein_100g")
    private Double protein100g;

    /** Fat content in grams per 100 g. */
    @Column(name = "fats_100g")
    private Double fats100g;

    /** Carbohydrate content in grams per 100 g. */
    @Column(name = "carbs_100g")
    private Double carbs100g;

    /** Vitamin A content in micrograms per 100 g. */
    @Column(name = "vitamin_a_mcg_100g")
    private Double vitaminA100g;

    /** Vitamin C content in milligrams per 100 g. */
    @Column(name = "vitamin_c_mg_100g")
    private Double vitaminC100g;

    /** Vitamin D content in micrograms per 100 g. */
    @Column(name = "vitamin_d_mcg_100g")
    private Double vitaminD100g;

    /** Vitamin E content in milligrams per 100 g. */
    @Column(name = "vitamin_e_mg_100g")
    private Double vitaminE100g;

    /** Vitamin B12 content in micrograms per 100 g. */
    @Column(name = "vitamin_b12_mcg_100g")
    private Double vitaminB12100g;

    /** Optional weight of the whole package in grams. */
    @Column(name = "package_weight_g")
    private Double packageWeightG;

    /** Optional weight of one serving in grams. */
    @Column(name = "serving_weight_g")
    private Double servingWeightG;

    /** Optional weight of one piece in grams, used to convert between grams and pieces. */
    @Column(name = "piece_weight_g")
    private Double pieceWeightG;

    /** True when the ingredient was verified by an administrator. Regular users cannot edit verified ingredients. */
    @Column(nullable = false)
    private boolean verified = false;

    /** True when the ingredient was soft-deleted and is no longer visible to users. */
    @Column(nullable = false)
    private boolean hidden = false;

    /** Date and time when the ingredient was created, set automatically. */
    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}