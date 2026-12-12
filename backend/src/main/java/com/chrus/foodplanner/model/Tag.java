package com.chrus.foodplanner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "tag")
@Getter @Setter
@NoArgsConstructor
public class Tag {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(unique = true, nullable = false)
    private String name;

    /** Optional English name shown when the UI language is English. */
    @Column(name = "name_en")
    private String nameEn;
}