package com.pharmapack.qms.production;

import org.springframework.data.jpa.repository.*;

import java.util.List;

public interface PackagingOrderRepository extends JpaRepository<PackagingOrder, Long> {
    @EntityGraph(attributePaths = {"batch", "line"})
    List<PackagingOrder> findAllByOrderByIdDesc();

    @EntityGraph(attributePaths = {"batch", "line"})
    List<PackagingOrder> findByBatchIdOrderByIdAsc(Long batchId);

    boolean existsByOrderNumber(String orderNumber);
}
