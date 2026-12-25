package com.chrus.foodplanner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Entity representing a meal (recipe) built from ingredients.
 * A meal can be private or shared to the global database, may be a variant of a parent meal,
 * and stores an optional English name and an ordered list of recipe steps.
 */
@Entity
@Table(name = "meal")
@Getter @Setter
@NoArgsConstructor
public class Meal {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @ManyToOne
    @JoinColumn(name = "parent_meal_id")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Meal parentMeal;

    @ManyToOne
    @JoinColumn(name = "leading_ingredient_id")
    private Ingredient leadingIngredient;

    @Column(nullable = false)
    private String name;

    @Column(name = "name_en")
    private String nameEn;

    @Column(name = "is_public", nullable = false)
    private boolean isPublic = false;

    @Column(name = "default_servings", nullable = false)
    private int defaultServings = 1;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "meal", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MealIngredient> ingredients;

    @OneToMany(mappedBy = "meal", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MealTag> tags;

    /**
     * Recipe instructions stored as ordered steps (step_order keeps the sequence).
     */
    @ElementCollection
    @CollectionTable(name = "meal_recipe_step", joinColumns = @JoinColumn(name = "meal_id"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    @OrderColumn(name = "step_order")
    @Column(name = "instruction", nullable = false, columnDefinition = "TEXT")
    private List<String> recipeSteps = new ArrayList<>();
}