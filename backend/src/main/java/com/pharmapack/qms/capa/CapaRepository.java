package com.pharmapack.qms.capa; import org.springframework.data.jpa.repository.*; import java.util.*; public interface CapaRepository extends JpaRepository<CapaAction,Long>{ @EntityGraph(attributePaths={"deviation","deviation.batch","deviation.batch.product"}) List<CapaAction> findAll(); @EntityGraph(attributePaths={"deviation","deviation.batch","deviation.batch.product"}) Optional<CapaAction> findById(Long id);
 @EntityGraph(attributePaths={"deviation","deviation.batch","deviation.batch.product"}) List<CapaAction> findByDeviationBatchIdOrderByIdAsc(Long batchId);
 long countByDeviationIdAndStatusNot(Long deviationId,String status);
 long countByStatusNotAndDueDateBefore(String status,java.time.LocalDate date);
}
