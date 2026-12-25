package com.chrus.foodplanner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.util.UUID;

/**
 * Entity representing a single product on a shopping list. The product is either an ingredient from the shared
 * database or a custom item with its own name, for example a non-food product. The item stores the amount to buy,
 * information about whether it was bought, and the pantry stock already subtracted from it.
 */
@Entity
@Table(name = "shopping_list_item")
@Getter @Setter
@NoArgsConstructor
public class ShoppingListItem {

    /** Unique identifier of the list item, generated automatically. */
    @Id
    @GeneratedValue
    private UUID id;

    /** Shopping list that contains the item. Deleting the list also deletes the item. */
    @ManyToOne
    @JoinColumn(name = "shopping_list_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ShoppingList shoppingList;

    /** Ingredient from the shared database. Null for a custom product. */
    @ManyToOne
    @JoinColumn(name = "ingredient_id")
    private Ingredient ingredient;

    /** Name of a custom product entered by the user. Null when the item is linked to an ingredient. */
    @Column(name = "custom_name")
    private String customName;

    /** Amount to buy, expressed in {@link #unit}. */
    @Column(nullable = false)
    private double amount;

    /** Unit of the amount, for example grams or pieces. */
    @Column(nullable = false)
    private String unit;

    /** True when the user marked the product as bought. */
    @Column(name = "is_bought", nullable = false)
    private boolean isBought = false;

    /**
     * Amount of pantry stock (in this item's unit) already subtracted from {@link #amount},
     * either during generation or by a later pantry deduction. Prevents subtracting the same
     * stock twice. Nullable so existing databases can be updated without a default value.
     */
    @Column(name = "pantry_deducted_amount")
    private Double pantryDeductedAmount;
}