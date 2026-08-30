package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.DieteticProfile;
import com.chrus.foodplanner.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface DieteticProfileRepository extends JpaRepository<DieteticProfile, UUID> {

    Optional<DieteticProfile> findByUser(User user);

    boolean existsByUser(User user);
}
