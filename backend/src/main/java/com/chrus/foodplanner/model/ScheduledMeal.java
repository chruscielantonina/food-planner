package com.chrus.foodplanner.model;

import com.chrus.foodplanner.model.enums.MealTypeEnum;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Entity representing a single entry in the user's meal schedule.
 * An entry contains either a meal or a standalone ingredient and is assigned to a specific date and type of meal.
 * The calendar and the diary share these entries, and an entry moved to the diary is marked as eaten.
 */
@Entity
@Table(name = "scheduled_meal")
@Getter @Setter
@NoArgsConstructor
public class ScheduledMeal {

    /** Unique identifier of the entry, generated automatically. */
    @Id
    @GeneratedValue
    private UUID id;

    /** Owner of the entry. Deleting the user also deletes the entry. */
    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    /** Scheduled meal. Null when the entry contains a standalone ingredient. */
    @ManyToOne
    @JoinColumn(name = "meal_id")
    private Meal meal;

    /** Scheduled standalone ingredient. Null when the entry contains a meal. */
    @ManyToOne
    @JoinColumn(name = "ingredient_id")
    private Ingredient ingredient;

    /** Meal prep batch from which the servings come. Null when the meal was not cooked as part of a batch. */
    @ManyToOne
    @JoinColumn(name = "batch_id")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private MealPrepBatch batch;

    /** Date for which the entry is planned. */
    @Column(name = "scheduled_date", nullable = false)
    private LocalDate scheduledDate;

    /** Optional time of the meal. */
    @Column(name = "scheduled_time")
    private LocalTime scheduledTime;

    /** Type of the meal during the day, for example breakfast or dinner. */
    @Enumerated(EnumType.STRING)
    @Column(name = "meal_type", nullable = false)
    private MealTypeEnum mealType;

    /** Number of servings eaten by the user. For a standalone ingredient, it is the amount in grams. */
    @Column(nullable = false)
    private double servings = 1;

    /**
     * Servings of a meal prep batch eaten by other people at this meal.
     * They are bought and cooked with the batch, but do not count in the user's balance.
     */
    @Column(name = "others_servings", nullable = false)
    private double othersServings = 0;

    /** True when the entry was moved to the diary. */
    @Column(name = "is_eaten", nullable = false)
    private boolean isEaten = false;

    /** True for the entry that represents the cooking of the whole batch, so its ingredients are counted only once. */
    @Column(name = "is_prep_day", nullable = false)
    private boolean isPrepDay = false;

    /**
     * True for entries added directly in the diary. They were never planned,
     * so the calendar, planned totals and shopping lists leave them out.
     */
    @Column(name = "added_in_diary", nullable = false)
    private boolean addedInDiary = false;

    /** Ingredients changed for this entry only. Empty means the entry uses its meal's recipe. */
    @OneToMany(mappedBy = "scheduledMeal", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<ScheduledMealIngredient> customIngredients = new ArrayList<>();

    /** Date and time when the entry was created, set automatically. */
    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /**
     * Checks whether the user changed the ingredients of this entry, so that its recipe is not used.
     * Entries that belong to a batch always use the recipe.
     *
     * @return true if the entry has its own list of ingredients
     */
    public boolean hasCustomIngredients() {
        return meal != null && batch == null && customIngredients != null && !customIngredients.isEmpty();
    }

    /**
     * Ensures before saving that the entry contains either a meal or an ingredient, but not both.
     *
     * @throws IllegalStateException if both or neither of them are set
     */
    @PrePersist
    @PreUpdate
    private void validateMealOrIngredient() {
        boolean hasMeal = meal != null;
        boolean hasIngredient = ingredient != null;

        if (hasMeal == hasIngredient) {
            throw new IllegalStateException(
                    "ScheduledMeal must have either meal or ingredient set, but not both."
            );
        }
    }
}
