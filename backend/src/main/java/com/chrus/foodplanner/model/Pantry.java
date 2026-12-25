package com.chrus.foodplanner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity representing the home pantry of a user.
 * Each user has one pantry, created automatically when it is first needed.
 * The products themselves are stored as separate {@link PantryItem} entries linked to the pantry.
 */
@Entity
@Table(name = "pantry")
@Getter
@Setter
@NoArgsConstructor
public class Pantry {

    /** Unique identifier of the pantry, generated automatically. */
    @Id
    @GeneratedValue
    private UUID id;

    /** Owner of the pantry. Deleting the user also deletes the pantry. */
    @OneToOne
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    /** Date and time of the last change to the pantry contents. */
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}