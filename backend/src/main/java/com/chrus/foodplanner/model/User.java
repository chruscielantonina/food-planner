package com.chrus.foodplanner.model;

import com.chrus.foodplanner.model.enums.RoleEnum;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entity representing a registered user of the application. It stores personal data, login credentials and the
 * role that decides whether the account has administrator rights. Most of the user's data, such as the dietetic
 * profile, pantry, schedule and shopping lists, is linked to this entity and removed together with the account.
 */
@Entity
@Table(name = "users")
@Setter @Getter
@NoArgsConstructor
public class User {

    /** Unique identifier of the user, generated automatically. */
    @Id
    @GeneratedValue
    private UUID id;

    /** First name of the user. */
    @Column(name = "first_name", nullable = false)
    private String firstName;

    /** Last name of the user. */
    @Column(name = "last_name", nullable = false)
    private String lastName;

    /** Email address used to log in, unique across all accounts. */
    @Column(unique = true, nullable = false)
    private String email;

    /** Date of birth, used to calculate the user's age for the calorie requirement. */
    @Column(name = "birth_date", nullable = false)
    private LocalDate dateOfBirth;

    /** Hash of the user's password. The plain text password is never stored. */
    @Column(name = "password_hash")
    private String passwordHash;

    /** Role of the user, which determines their permissions in the application. */
    @Enumerated(EnumType.STRING)
    private RoleEnum role;

    /** Date and time when the account was created, set automatically. */
    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
