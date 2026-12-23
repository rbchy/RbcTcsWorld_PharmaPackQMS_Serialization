package com.pharmapack.qms.pmc;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface MaterialTransactionRepository extends JpaRepository<MaterialTransaction, Long> {
    @EntityGraph(attributePaths = {"materialLot", "materialLot.material", "batch"})
    List<MaterialTransaction> findByBatchIdOrderByIdAsc(Long batchId);

    @EntityGraph(attributePaths = {"materialLot", "materialLot.material", "batch"})
    List<MaterialTransaction> findByBatchIsNotNullOrderByIdAsc();

    @EntityGraph(attributePaths = {"materialLot", "materialLot.material", "batch"})
    List<MaterialTransaction> findTop200ByOrderByIdDesc();

    @Query("select coalesce(sum(t.quantity), 0) from MaterialTransaction t "
            + "where t.materialLot.id = :lotId and t.batch.id = :batchId and t.transactionType = :type")
    BigDecimal total(@Param("lotId") Long lotId, @Param("batchId") Long batchId, @Param("type") TransactionType type);
}
