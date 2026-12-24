package com.pharmapack.qms.ipc;

import org.springframework.data.jpa.repository.*;

import java.util.*;

public interface InProcessCheckRepository extends JpaRepository<InProcessCheck, Long> {
    Optional<InProcessCheck> findFirstByProductionRunIdOrderByIdDesc(Long runId);

    @EntityGraph(attributePaths = {"productionRun", "productionRun.batch", "productionRun.line", "checkedBy"})
    List<InProcessCheck> findTop100ByOrderByIdDesc();

    @EntityGraph(attributePaths = {"productionRun", "productionRun.batch", "productionRun.line", "checkedBy"})
    List<InProcessCheck> findByProductionRunBatchIdOrderByIdAsc(Long batchId);
}
