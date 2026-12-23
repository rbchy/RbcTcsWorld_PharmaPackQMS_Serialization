package com.pharmapack.qms.clearance;

import org.springframework.data.jpa.repository.*;

import java.util.List;
import java.util.Optional;

public interface LineClearanceRepository extends JpaRepository<LineClearance, Long> {
    @EntityGraph(attributePaths = {"batch", "line", "performedBy", "decidedBy"})
    List<LineClearance> findTop100ByOrderByIdDesc();

    @EntityGraph(attributePaths = {"batch", "line", "performedBy", "decidedBy"})
    List<LineClearance> findByBatchIdOrderByIdAsc(Long batchId);

    Optional<LineClearance> findFirstByLineIdOrderByIdDesc(Long lineId);
}
