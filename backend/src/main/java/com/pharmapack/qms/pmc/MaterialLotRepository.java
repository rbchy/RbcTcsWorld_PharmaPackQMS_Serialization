package com.pharmapack.qms.pmc;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MaterialLotRepository extends JpaRepository<MaterialLot, Long> {
    @EntityGraph(attributePaths = {"material", "supplier"})
    List<MaterialLot> findAllByOrderByIdDesc();

    /** Locks the lot row, so two issues at the same moment cannot both spend the same stock. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from MaterialLot l where l.id = :id")
    Optional<MaterialLot> findForUpdate(@Param("id") Long id);

    boolean existsByMaterialIdAndLotNumber(Long materialId, String lotNumber);

    long countByStatus(LotStatus status);
}
