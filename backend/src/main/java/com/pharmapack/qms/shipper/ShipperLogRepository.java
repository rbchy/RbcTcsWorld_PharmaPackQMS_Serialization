package com.pharmapack.qms.shipper;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ShipperLogRepository extends JpaRepository<ShipperLog, Long> {
    @EntityGraph(attributePaths = {"productionRun", "productionRun.line", "shift", "recordedBy"})
    List<ShipperLog> findByPlanIdOrderByIdAsc(Long planId);

    @Query("select distinct l.plan.batch.id from ShipperLog l where l.workDate between :first and :last order by l.plan.batch.id")
    List<Long> batchesPackedBetween(@Param("first") LocalDate first, @Param("last") LocalDate last);
}
