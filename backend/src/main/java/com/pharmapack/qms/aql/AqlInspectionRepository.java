package com.pharmapack.qms.aql; import org.springframework.data.jpa.repository.*; import java.util.*; public interface AqlInspectionRepository extends JpaRepository<AqlInspection,Long>{ @EntityGraph(attributePaths={"batch","batch.product","aqlPlan"}) @Query("select a from AqlInspection a") List<AqlInspection> findAllWithRefs(); @EntityGraph(attributePaths={"batch","batch.product","aqlPlan"}) Optional<AqlInspection> findById(Long id);
 @EntityGraph(attributePaths={"batch","batch.product","aqlPlan"}) List<AqlInspection> findByBatchIdOrderByIdAsc(Long batchId);
 long countByResult(String result);
}
