package com.pharmapack.qms.auth;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface LoginLockRepository extends JpaRepository<LoginLock, Long> {
    /** Parallel guesses are counted one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from LoginLock l where l.userId = :userId")
    Optional<LoginLock> findForUpdate(@Param("userId") Long userId);
}
