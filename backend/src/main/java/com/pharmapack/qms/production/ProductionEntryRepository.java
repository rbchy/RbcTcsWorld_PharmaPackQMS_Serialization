package com.pharmapack.qms.production; import org.springframework.data.jpa.repository.*; import java.util.*; public interface ProductionEntryRepository extends JpaRepository<ProductionEntry,Long>{ @EntityGraph(attributePaths={"productionRun","productionRun.batch","productionRun.batch.product","productionRun.line","productionRun.equipment"}) List<ProductionEntry> findByProductionRunIdOrderByEntryTimeAsc(Long id); @EntityGraph(attributePaths={"productionRun","productionRun.batch","productionRun.batch.product"}) Optional<ProductionEntry> findById(Long id);
 @EntityGraph(attributePaths={"productionRun","productionRun.batch"}) List<ProductionEntry> findByProductionRunBatchIdOrderByIdAsc(Long batchId);
 @Query("select coalesce(sum(e.quantityProduced),0) from ProductionEntry e") java.math.BigDecimal totalProduced();
 @Query("select coalesce(sum(e.quantityGood),0) from ProductionEntry e") java.math.BigDecimal totalGood();
 boolean existsByProductionRunId(Long runId);
 List<ProductionEntry> findByProductionRunIdAndIdGreaterThanOrderByIdAsc(Long runId,Long id);
}
