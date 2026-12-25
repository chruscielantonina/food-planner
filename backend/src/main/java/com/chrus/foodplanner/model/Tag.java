package com.chrus.foodplanner.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/**
 * Entity representing a tag that categorizes meals, for example vegan, breakfast or gluten-free.
 * Tags are shared by all users and can be assigned to meals or used to filter them.
 * They can also be selected in the dietetic profile as exclusions.
 */
@Entity
@Table(name = "tag")
@Getter @Setter
@NoArgsConstructor
public class Tag {

    /** Unique identifier of the tag, generated automatically. */
    @Id
    @GeneratedValue
    private UUID id;

    /** Main name of the tag, usually in Polish, unique across all tags. */
    @Column(unique = true, nullable = false)
    private String name;

    /** Optional English name shown when the UI language is English. */
    @Column(name = "name_en")
    private String nameEn;
}