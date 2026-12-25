package com.chrus.foodplanner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.util.UUID;

/**
 * Entity representing a single dietary exclusion set by a user, for example an allergen or a disliked product.
 * Each exclusion points to either one ingredient or one tag, never both.
 * Meals that contain an excluded ingredient or tag are left out of generated plans and recommendations.
 */
@Entity
@Table(name = "user_exclusion")
@Getter
@Setter
@NoArgsConstructor
public class UserExclusion {

    /** Unique identifier of the exclusion, generated automatically. */
    @Id
    @GeneratedValue
    private UUID id;

    /** User who set the exclusion. Deleting the user also deletes the exclusion. */
    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    /** Excluded ingredient. Null when the exclusion refers to a tag. */
    @ManyToOne
    @JoinColumn(name = "ingredient_id")
    private Ingredient ingredient;

    /** Excluded tag. Null when the exclusion refers to an ingredient. */
    @ManyToOne
    @JoinColumn(name = "tag_id")
    private Tag tag;
}