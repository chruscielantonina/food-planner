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

@Entity
@Table(name = "scheduled_meal")
@Getter @Setter
@NoArgsConstructor
public class ScheduledMeal {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @ManyToOne
    @JoinColumn(name = "meal_id")
    private Meal meal;

    @ManyToOne
    @JoinColumn(name = "ingredient_id")
    private Ingredient ingredient;

    @ManyToOne
    @JoinColumn(name = "batch_id")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private MealPrepBatch batch;

    @Column(name = "scheduled_date", nullable = false)
    private LocalDate scheduledDate;

    @Column(name = "scheduled_time")
    private LocalTime scheduledTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "meal_type", nullable = false)
    private MealTypeEnum mealType;

    @Column(nullable = false)
    private double servings = 1;

    /**
     * Servings of a meal prep batch eaten by other people at this meal.
     * They are bought and cooked with the batch, but do not count in the user's balance.
     */
    @Column(name = "others_servings", nullable = false)
    private double othersServings = 0;

    @Column(name = "is_eaten", nullable = false)
    private boolean isEaten = false;

    @Column(name = "is_prep_day", nullable = false)
    private boolean isPrepDay = false;

    /**
     * True for entries added directly in the diary. They were never planned,
     * so the calendar, planned totals and shopping lists leave them out.
     */
    @Column(name = "added_in_diary", nullable = false)
    private boolean addedInDiary = false;

    /**
     * Ingredients changed for this entry only. Empty means the entry uses its meal's recipe.
     */
    @OneToMany(mappedBy = "scheduledMeal", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<ScheduledMealIngredient> customIngredients = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /**
     * True when the user changed the ingredients of this entry, so its recipe is not used.
     */
    public boolean hasCustomIngredients() {
        return meal != null && batch == null && customIngredients != null && !customIngredients.isEmpty();
    }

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
