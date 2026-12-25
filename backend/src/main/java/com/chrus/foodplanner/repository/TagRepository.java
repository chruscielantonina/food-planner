package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.Tag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Repository interface for managing {@link Tag} entities in the database.
 * It provides a sorted list of tags and methods that check whether a name is already taken.
 * Both the Polish and English names are taken into account, so that tags are not duplicated.
 */
@Repository
public interface TagRepository extends JpaRepository<Tag, UUID> {

    /**
     * Retrieves all tags sorted alphabetically by their main name.
     *
     * @return a sorted list of all tags
     */
    List<Tag> findAllByOrderByNameAsc();

    /**
     * Checks whether a tag with the given main name already exists, ignoring case.
     *
     * @param name the name to check
     * @return true if the name is already used, false otherwise
     */
    boolean existsByNameIgnoreCase(String name);

    /**
     * Checks whether any tag already uses one of the given (lowercase) names as its Polish or English name.
     *
     * @param names the lowercase names to check
     * @return true if at least one of the names is already used, false otherwise
     */
    @Query("SELECT COUNT(t) > 0 FROM Tag t WHERE LOWER(t.name) IN :names OR LOWER(t.nameEn) IN :names")
    boolean existsByAnyName(@Param("names") Collection<String> names);

    /**
     * Same as {@link #existsByAnyName(Collection)}, but ignores the tag that is being edited.
     *
     * @param names      the lowercase names to check
     * @param excludedId the unique identifier of the tag to ignore
     * @return true if another tag already uses at least one of the names, false otherwise
     */
    @Query("SELECT COUNT(t) > 0 FROM Tag t WHERE t.id <> :excludedId AND (LOWER(t.name) IN :names OR LOWER(t.nameEn) IN :names)")
    boolean existsByAnyNameExcluding(@Param("names") Collection<String> names, @Param("excludedId") UUID excludedId);
}