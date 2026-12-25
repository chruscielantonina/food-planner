package com.chrus.foodplanner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.util.UUID;

/**
 * Entity representing a single ingredient used in a meal.
 * It links a meal with an ingredient from the shared database and stores the amount needed.
 * The weight refers to the whole recipe, that is, to the default number of servings of the meal.
 */
@Entity
@Table(name = "meal_ingredient")
@Getter @Setter
@NoArgsConstructor
public class MealIngredient {

    /** Unique identifier of the entry, generated automatically. */
    @Id
    @GeneratedValue
    private UUID id;

    /** Meal that contains the ingredient. Deleting the meal also deletes this entry. */
    @ManyToOne
    @JoinColumn(name = "meal_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Meal meal;

    /** Ingredient used in the meal. */
    @ManyToOne
    @JoinColumn(name = "ingredient_id", nullable = false)
    private Ingredient ingredient;

    /** Weight of the ingredient in grams for the whole recipe. */
    @Column(name = "weight_g", nullable = false)
    private double weightG;
}