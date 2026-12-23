package com.pharmapack.qms.closing;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LotClosingRepository extends JpaRepository<LotClosing, Long> {
    Optional<LotClosing> findByBatchId(Long batchId);

    boolean existsByBatchIdAndStatus(Long batchId, String status);
}
