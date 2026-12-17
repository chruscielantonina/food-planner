package com.chrus.foodplanner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.util.UUID;

/**
 * One ingredient of a scheduled meal whose ingredients were changed for that entry only.
 * The meal's recipe stays untouched; the amount is stored in grams for one serving,
 * so changing the number of servings scales the whole list.
 */
@Entity
@Table(name = "scheduled_meal_ingredient")
@Getter @Setter
@NoArgsConstructor
public class ScheduledMealIngredient {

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

    @Column(name = "grams_per_serving", nullable = false)
    private double gramsPerServing;

    /** Order of the ingredient in the list shown to the user */
    @Column(nullable = false)
    private int position;
}
