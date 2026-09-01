package com.chrus.foodplanner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "pantry_item")
@Getter
@Setter
@NoArgsConstructor
public class PantryItem {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne
    @JoinColumn(name = "pantry_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Pantry pantry;

    @ManyToOne
    @JoinColumn(name = "ingredient_id")
    private Ingredient ingredient;

    @Column(name = "custom_name")
    private String customName;

    @Column(nullable = false)
    private double amount;

    @Column(nullable = false)
    private String unit;

    @Column(name = "expiration_date")
    private LocalDate expirationDate;
}