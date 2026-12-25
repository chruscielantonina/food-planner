package com.chrus.foodplanner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity representing a meal marked as a favorite by a user. It links one user with one meal, and a unique
 * constraint ensures that the same meal can be added to favorites only once. Favorite meals can be used as a
 * source of meals when a plan is generated.
 */
@Entity
@Table(
        name = "user_favorite_meal",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "meal_id"})
)
@Getter
@Setter
@NoArgsConstructor
public class UserFavoriteMeal {

    /** Unique identifier of the favorite entry, generated automatically. */
    @Id
    @GeneratedValue
    private UUID id;

    /** User who added the meal to favorites. Deleting the user also deletes this entry. */
    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    /** Meal marked as a favorite. Deleting the meal also deletes this entry. */
    @ManyToOne(optional = false)
    @JoinColumn(name = "meal_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Meal meal;

    /** Date and time when the meal was added to favorites, set automatically. */
    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}