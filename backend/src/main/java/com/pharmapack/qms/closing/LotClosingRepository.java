package com.pharmapack.qms.closing;

import org.springframework.data.jpa.repository.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface LotClosingRepository extends JpaRepository<LotClosing, Long> {
    Optional<LotClosing> findByBatchId(Long batchId);

    List<LotClosing> findByStatus(String status);

    @EntityGraph(attributePaths = {"batch", "batch.product", "closedBy"})
    List<LotClosing> findByClosedAtGreaterThanEqualAndClosedAtLessThanOrderByClosedAtAsc(LocalDateTime from, LocalDateTime before);

    boolean existsByBatchIdAndStatus(Long batchId, String status);
}
