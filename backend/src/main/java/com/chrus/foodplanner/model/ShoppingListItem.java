package com.chrus.foodplanner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.util.UUID;

@Entity
@Table(name = "shopping_list_item")
@Getter @Setter
@NoArgsConstructor
public class ShoppingListItem {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne
    @JoinColumn(name = "shopping_list_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ShoppingList shoppingList;

    @ManyToOne
    @JoinColumn(name = "ingredient_id")
    private Ingredient ingredient;

    @Column(name = "custom_name")
    private String customName;

    @Column(nullable = false)
    private double amount;

    @Column(nullable = false)
    private String unit;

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