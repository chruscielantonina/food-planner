package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.Pantry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PantryRepository extends JpaRepository<Pantry, UUID> {

    Optional<Pantry> findByUserId(UUID userId);
}
