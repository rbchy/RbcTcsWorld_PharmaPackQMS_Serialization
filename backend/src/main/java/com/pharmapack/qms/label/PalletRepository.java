package com.pharmapack.qms.label;

import org.springframework.data.jpa.repository.*;

import java.util.List;

public interface PalletRepository extends JpaRepository<Pallet, Long> {
    @EntityGraph(attributePaths = "createdBy")
    List<Pallet> findByBatchIdOrderByPalletNumberAsc(Long batchId);
}
