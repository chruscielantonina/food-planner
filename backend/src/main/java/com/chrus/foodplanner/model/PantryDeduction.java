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
 * Records how much of a pantry product was used up by a meal moved to the diary.
 * The amount is kept in the unit of the pantry row it came from, together with that row's
 * expiration date, so the exact stock can be returned when the meal leaves the diary,
 * even if the pantry row itself was removed after reaching zero.
 */
@Entity
@Table(name = "pantry_deduction")
@Getter
@Setter
@NoArgsConstructor
public class PantryDeduction {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne
    @JoinColumn(name = "scheduled_meal_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ScheduledMeal scheduledMeal;

    @ManyToOne
    @JoinColumn(name = "ingredient_id", nullable = false)
    private Ingredient ingredient;

    @Column(nullable = false)
    private double amount;

    @Column(nullable = false)
    private String unit;

    @Column(name = "expiration_date")
    private LocalDate expirationDate;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
