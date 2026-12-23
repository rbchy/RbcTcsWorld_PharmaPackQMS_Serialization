package com.pharmapack.qms.master;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface LineRepository extends JpaRepository<PackagingLine, Long> {
    /** Locks the line row, so a run cannot start on a line at the same moment as it is cleared or started by someone else. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from PackagingLine l where l.id = :id")
    Optional<PackagingLine> findForUpdate(@Param("id") Long id);
}
