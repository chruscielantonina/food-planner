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
 * A meal can be private or shared to the global database, and it may be a variant of another meal.
 * Besides ingredients and tags, it stores an optional English name and an ordered list of recipe steps.
 */
@Entity
@Table(name = "meal")
@Getter @Setter
@NoArgsConstructor
public class Meal {

    /** Unique identifier of the meal, generated automatically. */
    @Id
    @GeneratedValue
    private UUID id;

    /**
     * Owner of the meal. Deleting the user also deletes the meal, unless other users still use it and it was first
     * transferred to an administrator.
     */
    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    /** Meal on which this variant is based. Null when the meal is not a variant or the base meal was deleted. */
    @ManyToOne
    @JoinColumn(name = "parent_meal_id")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Meal parentMeal;

    /**
     * Main ingredient of the meal, used to avoid repeating the same ingredient during one day. When null, the
     * heaviest ingredient is used instead.
     */
    @ManyToOne
    @JoinColumn(name = "leading_ingredient_id")
    private Ingredient leadingIngredient;

    /** Main name of the meal, usually in Polish. */
    @Column(nullable = false)
    private String name;

    /** Optional English name shown when the UI language is English. */
    @Column(name = "name_en")
    private String nameEn;

    /** True when the meal is shared to the global database and visible to all users. */
    @Column(name = "is_public", nullable = false)
    private boolean isPublic = false;

    /** Number of servings obtained from the ingredient amounts given in the recipe. */
    @Column(name = "default_servings", nullable = false)
    private int defaultServings = 1;

    /** Date and time when the meal was created, set automatically. */
    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /** Ingredients of the meal with their weights. They are saved and deleted together with the meal. */
    @OneToMany(mappedBy = "meal", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MealIngredient> ingredients;

    /** Tags assigned to the meal. The assignments are saved and deleted together with the meal. */
    @OneToMany(mappedBy = "meal", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MealTag> tags;

    /** Recipe instructions stored as ordered steps (step_order keeps the sequence). */
    @ElementCollection
    @CollectionTable(name = "meal_recipe_step", joinColumns = @JoinColumn(name = "meal_id"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    @OrderColumn(name = "step_order")
    @Column(name = "instruction", nullable = false, columnDefinition = "TEXT")
    private List<String> recipeSteps = new ArrayList<>();
}