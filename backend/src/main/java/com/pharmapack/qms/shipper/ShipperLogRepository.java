package com.pharmapack.qms.shipper;

import org.springframework.data.jpa.repository.*;

import java.util.List;

public interface ShipperLogRepository extends JpaRepository<ShipperLog, Long> {
    @EntityGraph(attributePaths = {"productionRun", "productionRun.line", "shift", "recordedBy"})
    List<ShipperLog> findByPlanIdOrderByIdAsc(Long planId);
}
