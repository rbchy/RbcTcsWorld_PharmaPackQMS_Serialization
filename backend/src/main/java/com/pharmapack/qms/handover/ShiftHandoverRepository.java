package com.pharmapack.qms.handover;

import org.springframework.data.jpa.repository.*;

import java.util.List;
import java.util.Optional;

public interface ShiftHandoverRepository extends JpaRepository<ShiftHandover, Long> {
    @EntityGraph(attributePaths = {"productionRun", "productionRun.batch", "productionRun.line", "fromShift", "toShift", "handedOverBy", "acceptedBy"})
    List<ShiftHandover> findTop100ByOrderByIdDesc();

    @EntityGraph(attributePaths = {"productionRun", "productionRun.batch", "productionRun.line", "fromShift", "toShift", "handedOverBy", "acceptedBy"})
    List<ShiftHandover> findByProductionRunBatchIdOrderByIdAsc(Long batchId);

    Optional<ShiftHandover> findFirstByProductionRunIdOrderByIdDesc(Long runId);

    boolean existsByProductionRunIdAndStatus(Long runId, HandoverStatus status);
}
