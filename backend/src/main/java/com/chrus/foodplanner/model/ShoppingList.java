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
 * Entity representing a shopping list saved by a user.
 * A list can be generated from the meal schedule for a selected date range or created manually without any dates.
 * Its products are stored as separate {@link ShoppingListItem} entries linked to the list.
 */
@Entity
@Table(name = "shopping_list")
@Getter
@Setter
@NoArgsConstructor
public class ShoppingList {

    /** Unique identifier of the shopping list, generated automatically. */
    @Id
    @GeneratedValue
    private UUID id;

    /** Owner of the list. Deleting the user also deletes the list. */
    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    /** Name of the list, entered by the user or created automatically. */
    @Column(name = "name")
    private String name;

    /** Start of the planned date range. Null for a manually created list without a date range. */
    @Column(name = "date_from")
    private LocalDate dateFrom;

    /** End of the planned date range. Null for a manually created list without a date range. */
    @Column(name = "date_to")
    private LocalDate dateTo;

    /** Date and time when the list was created, set automatically. */
    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
