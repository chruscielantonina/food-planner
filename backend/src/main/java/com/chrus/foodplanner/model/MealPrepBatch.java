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
 * Entity representing a batch of one meal cooked in advance for several servings. The servings can be assigned to
 * different days in the calendar, and some of them can be intended for other people. The batch keeps track of how
 * many servings have not been assigned yet.
 */
@Entity
@Table(name = "meal_prep_batch")
@Getter @Setter
@NoArgsConstructor
public class MealPrepBatch {

    /** Unique identifier of the batch, generated automatically. */
    @Id
    @GeneratedValue
    private UUID id;

    /** User who planned the batch. Deleting the user also deletes the batch. */
    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    /** Meal cooked in this batch. */
    @ManyToOne
    @JoinColumn(name = "meal_id", nullable = false)
    private Meal meal;

    /** Date on which the batch is cooked. */
    @Column(name = "cooked_date", nullable = false)
    private LocalDate cookedDate;

    /** Total number of cooked servings, including those for other people. */
    @Column(name = "total_servings", nullable = false)
    private double totalServings;

    /** Number of servings not yet assigned to the calendar. */
    @Column(name = "remaining_servings", nullable = false)
    private double remainingServings;

    /** Date and time when the batch was created, set automatically. */
    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}