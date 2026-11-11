package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.Tag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface TagRepository extends JpaRepository<Tag, UUID> {
    List<Tag> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);
}
