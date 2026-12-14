package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.Tag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface TagRepository extends JpaRepository<Tag, UUID> {
    List<Tag> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);

    /**
     * Checks whether any tag already uses one of the given (lowercase) names as its Polish or English name.
     */
    @Query("SELECT COUNT(t) > 0 FROM Tag t WHERE LOWER(t.name) IN :names OR LOWER(t.nameEn) IN :names")
    boolean existsByAnyName(@Param("names") Collection<String> names);

    /**
     * Same as {@link #existsByAnyName(Collection)}, but ignores the tag that is being edited.
     */
    @Query("SELECT COUNT(t) > 0 FROM Tag t WHERE t.id <> :excludedId AND (LOWER(t.name) IN :names OR LOWER(t.nameEn) IN :names)")
    boolean existsByAnyNameExcluding(@Param("names") Collection<String> names, @Param("excludedId") UUID excludedId);
}