package com.chrus.foodplanner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity recording how much of a pantry product was used up by a meal moved to the diary. The amount is kept in
 * the unit of the pantry item it came from, together with the expiration date of that item. This makes it possible
 * to return the exact stock when the meal leaves the diary, even if the pantry item itself was removed after
 * reaching zero.
 */
@Entity
@Table(name = "pantry_deduction")
@Getter
@Setter
@NoArgsConstructor
public class PantryDeduction {

    /** Unique identifier of the deduction, generated automatically. */
    @Id
    @GeneratedValue
    private UUID id;

    /** Diary entry that used the product. Deleting the entry also deletes the deduction. */
    @ManyToOne
    @JoinColumn(name = "scheduled_meal_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ScheduledMeal scheduledMeal;

    /** Ingredient taken from the pantry. */
    @ManyToOne
    @JoinColumn(name = "ingredient_id", nullable = false)
    private Ingredient ingredient;

    /** Amount taken from the pantry, expressed in {@link #unit}. */
    @Column(nullable = false)
    private double amount;

    /** Unit of the pantry item from which the amount was taken. */
    @Column(nullable = false)
    private String unit;

    /** Expiration date of the pantry item. Null when the item had no date. */
    @Column(name = "expiration_date")
    private LocalDate expirationDate;

    /** Date and time when the deduction was created, set automatically. */
    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
