package com.pharmapack.qms.label;

import org.springframework.data.jpa.repository.*;

import java.util.List;

public interface LabelPrintRepository extends JpaRepository<LabelPrint, Long> {
    @EntityGraph(attributePaths = "printedBy")
    List<LabelPrint> findByBatchIdOrderByIdAsc(Long batchId);

    boolean existsByBatchId(Long batchId);
}
