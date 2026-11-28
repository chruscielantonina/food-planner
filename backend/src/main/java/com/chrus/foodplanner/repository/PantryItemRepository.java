package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.PantryItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PantryItemRepository extends JpaRepository<PantryItem, UUID> {

    @Query("SELECT pi FROM PantryItem pi WHERE pi.pantry.id = :pantryId ORDER BY pi.expirationDate ASC NULLS LAST, pi.id ASC")
    List<PantryItem> findAllByPantryIdOrderByExpirationDate(@Param("pantryId") UUID pantryId);

    Optional<PantryItem> findByIdAndPantryUserId(UUID id, UUID userId);

    @Query("SELECT pi FROM PantryItem pi WHERE pi.pantry.user.id = :userId AND pi.expirationDate IS NOT NULL AND pi.expirationDate <= :thresholdDate ORDER BY pi.expirationDate ASC")
    List<PantryItem> findExpiringItems(@Param("userId") UUID userId, @Param("thresholdDate") LocalDate thresholdDate);

    @Modifying
    @Query("DELETE FROM PantryItem pi WHERE pi.pantry.id = :pantryId AND pi.expirationDate IS NOT NULL AND pi.expirationDate < :today")
    int deleteExpiredByPantryId(@Param("pantryId") UUID pantryId, @Param("today") LocalDate today);

}
