package com.pharmapack.qms.production; import org.springframework.data.jpa.repository.*; import java.util.*; public interface ProductionRunRepository extends JpaRepository<ProductionRun,Long>{ @EntityGraph(attributePaths={"batch","batch.product","line","equipment"}) @Query("select p from ProductionRun p") List<ProductionRun> findAllWithRefs(); @EntityGraph(attributePaths={"batch","batch.product","line","equipment"}) Optional<ProductionRun> findById(Long id);
 @EntityGraph(attributePaths={"batch","batch.product","line","equipment"}) List<ProductionRun> findByBatchIdOrderByIdAsc(Long batchId);
 Optional<ProductionRun> findFirstByLineIdOrderByIdDesc(Long lineId);
 Optional<ProductionRun> findFirstByLineIdAndStatus(Long lineId,String status);
 /** Locks the run, so entries, handover and finish cannot overtake each other. */
 @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE) @Query("select r from ProductionRun r where r.id=:id") Optional<ProductionRun> findForUpdate(@org.springframework.data.repository.query.Param("id") Long id);
}
