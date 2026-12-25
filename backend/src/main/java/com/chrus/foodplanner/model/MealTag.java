package com.chrus.foodplanner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.util.UUID;

/**
 * Entity representing the assignment of a tag to a meal. It connects the two entities in a many-to-many
 * relationship, so one meal can have many tags and one tag can be used by many meals. Tags are used to filter
 * meals and to apply the user's dietary exclusions.
 */
@Entity
@Table(name = "meal_tag")
@Getter @Setter
@NoArgsConstructor
public class MealTag {

    /** Unique identifier of the assignment, generated automatically. */
    @Id
    @GeneratedValue
    private UUID id;

    /** Meal to which the tag is assigned. Deleting the meal also deletes the assignment. */
    @ManyToOne
    @JoinColumn(name = "meal_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Meal meal;

    /** Tag assigned to the meal. */
    @ManyToOne
    @JoinColumn(name = "tag_id", nullable = false)
    private Tag tag;
}