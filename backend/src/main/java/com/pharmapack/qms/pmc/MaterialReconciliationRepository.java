package com.pharmapack.qms.pmc;

import org.springframework.data.jpa.repository.*;

import java.util.List;
import java.util.Optional;

public interface MaterialReconciliationRepository extends JpaRepository<MaterialReconciliation, Long> {
    @EntityGraph(attributePaths = {"materialLot", "materialLot.material", "batch"})
    List<MaterialReconciliation> findByBatchIdOrderByIdAsc(Long batchId);

    Optional<MaterialReconciliation> findByBatchIdAndMaterialLotId(Long batchId, Long lotId);
}
