package com.pharmapack.qms.serialization; import org.springframework.data.jpa.repository.*; import java.util.*;
public interface SerializedUnitRepository extends JpaRepository<SerializedUnit,Long>{
 @EntityGraph(attributePaths={"batch","batch.product","parent"}) List<SerializedUnit> findByBatchIdOrderByIdAsc(Long batchId);
 @EntityGraph(attributePaths={"batch","batch.product","parent"}) Optional<SerializedUnit> findBySerialNumber(String serialNumber);
 @EntityGraph(attributePaths={"batch","batch.product","parent"}) List<SerializedUnit> findByParentId(Long parentId);
 long countByBatchId(Long batchId);
 /** One row per level and status; a batch can hold 100,000 serials, so they are counted, not loaded. */
 @Query("select new com.pharmapack.qms.serialization.SerialCount(u.aggregationLevel, u.status, count(u)) from SerializedUnit u where u.batch.id = :batchId group by u.aggregationLevel, u.status order by u.aggregationLevel, u.status")
 List<SerialCount> countByLevelAndStatus(@org.springframework.data.repository.query.Param("batchId") Long batchId);
 long countByStatusIn(Collection<String> statuses);
}
