package com.pharmapack.qms.pmc;

import org.springframework.data.jpa.repository.*;

import java.util.List;
import java.util.Optional;

public interface MaterialInspectionRepository extends JpaRepository<MaterialInspection, Long> {
    @EntityGraph(attributePaths = "materialLot")
    List<MaterialInspection> findByMaterialLotIdOrderByIdDesc(Long lotId);

    Optional<MaterialInspection> findFirstByMaterialLotIdOrderByIdDesc(Long lotId);
}
