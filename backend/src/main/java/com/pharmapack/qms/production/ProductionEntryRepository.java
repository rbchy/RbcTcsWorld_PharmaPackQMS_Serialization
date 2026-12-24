package com.pharmapack.qms.production; import org.springframework.data.jpa.repository.*; import java.util.*; public interface ProductionEntryRepository extends JpaRepository<ProductionEntry,Long>{ @EntityGraph(attributePaths={"productionRun","productionRun.batch","productionRun.batch.product","productionRun.line","productionRun.equipment"}) List<ProductionEntry> findByProductionRunIdOrderByEntryTimeAsc(Long id); @EntityGraph(attributePaths={"productionRun","productionRun.batch","productionRun.batch.product"}) Optional<ProductionEntry> findById(Long id);
 @EntityGraph(attributePaths={"productionRun","productionRun.batch"}) List<ProductionEntry> findByProductionRunBatchIdOrderByIdAsc(Long batchId);
 @Query("select coalesce(sum(e.quantityProduced),0) from ProductionEntry e") java.math.BigDecimal totalProduced();
 @Query("select coalesce(sum(e.quantityGood),0) from ProductionEntry e") java.math.BigDecimal totalGood();
 interface BatchTotal { Long getBatchId(); java.math.BigDecimal getGood(); java.math.BigDecimal getReject(); }
 @Query("select e.productionRun.batch.id as batchId, coalesce(sum(e.quantityGood),0) as good, coalesce(sum(e.quantityReject),0) as reject from ProductionEntry e group by e.productionRun.batch.id") List<BatchTotal> totalsByBatch();
 boolean existsByProductionRunId(Long runId);
 List<ProductionEntry> findByProductionRunIdAndIdGreaterThanOrderByIdAsc(Long runId,Long id);
}
