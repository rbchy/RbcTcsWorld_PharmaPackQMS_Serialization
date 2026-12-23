package com.pharmapack.qms.deviation; import org.springframework.data.jpa.repository.*; import java.util.*; public interface DeviationRepository extends JpaRepository<Deviation,Long>{ @EntityGraph(attributePaths={"batch","batch.product"}) List<Deviation> findAll(); @EntityGraph(attributePaths={"batch","batch.product"}) Optional<Deviation> findById(Long id); boolean existsByDeviationNumber(String n);
 @EntityGraph(attributePaths={"batch","batch.product"}) List<Deviation> findByBatchIdOrderByIdAsc(Long batchId);
 long countByStatusNot(String status);
}
