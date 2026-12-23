package com.pharmapack.qms.shipper;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ShipperPlanRepository extends JpaRepository<ShipperPlan, Long> {
    Optional<ShipperPlan> findByBatchId(Long batchId);

    /** Locks the plan of a batch, so two people cannot be given the same first shipper number. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ShipperPlan p where p.batch.id = :batchId")
    Optional<ShipperPlan> findForUpdate(@Param("batchId") Long batchId);
}
