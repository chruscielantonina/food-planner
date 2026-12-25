package com.chrus.foodplanner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Entity representing a single product stored in the user's pantry.
 * The product is either an ingredient from the shared database or a custom item with its own name.
 * The same product with a different unit or expiration date is stored as a separate item.
 */
@Entity
@Table(name = "pantry_item")
@Getter
@Setter
@NoArgsConstructor
public class PantryItem {

    /** Unique identifier of the pantry item, generated automatically. */
    @Id
    @GeneratedValue
    private UUID id;

    /** Pantry that contains the item. Deleting the pantry also deletes the item. */
    @ManyToOne
    @JoinColumn(name = "pantry_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Pantry pantry;

    /** Ingredient from the shared database. Null for a custom product. */
    @ManyToOne
    @JoinColumn(name = "ingredient_id")
    private Ingredient ingredient;

    /** Name of a custom product entered by the user. Null when the item is linked to an ingredient. */
    @Column(name = "custom_name")
    private String customName;

    /** Available amount of the product, expressed in {@link #unit}. */
    @Column(nullable = false)
    private double amount;

    /** Unit of the amount, for example grams or pieces. */
    @Column(nullable = false)
    private String unit;

    /** Optional expiration date of the product. */
    @Column(name = "expiration_date")
    private LocalDate expirationDate;
}