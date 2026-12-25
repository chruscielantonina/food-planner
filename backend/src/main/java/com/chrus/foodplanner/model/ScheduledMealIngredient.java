package com.chrus.foodplanner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.util.UUID;

/**
 * Entity representing one ingredient of a scheduled meal whose ingredients were changed for that entry only.
 * The meal's recipe stays untouched.
 * The amount is stored in grams for one serving, so changing the number of servings scales the whole list.
 */
@Entity
@Table(name = "scheduled_meal_ingredient")
@Getter @Setter
@NoArgsConstructor
public class ScheduledMealIngredient {

    /** Unique identifier of the entry, generated automatically. */
    @Id
    @GeneratedValue
    private UUID id;

    /** Scheduled meal to which the ingredient belongs. Deleting it also deletes this ingredient entry. */
    @ManyToOne
    @JoinColumn(name = "scheduled_meal_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ScheduledMeal scheduledMeal;

    /** Ingredient used in the scheduled meal. */
    @ManyToOne
    @JoinColumn(name = "ingredient_id", nullable = false)
    private Ingredient ingredient;

    /** Amount of the ingredient in grams for one serving. */
    @Column(name = "grams_per_serving", nullable = false)
    private double gramsPerServing;

    /** Order of the ingredient in the list shown to the user. */
    @Column(nullable = false)
    private int position;
}
