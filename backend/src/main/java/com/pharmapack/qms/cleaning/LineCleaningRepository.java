package com.pharmapack.qms.cleaning;

import org.springframework.data.jpa.repository.*;

import java.util.*;

public interface LineCleaningRepository extends JpaRepository<LineCleaning, Long> {
    List<LineCleaning> findTop100ByOrderByIdDesc();

    List<LineCleaning> findByIdInOrderByIdAsc(Collection<Long> ids);

    /** The latest cleaning of the whole line, whatever became of it. */
    Optional<LineCleaning> findFirstByLineIdAndEquipmentIsNullOrderByIdDesc(Long lineId);
}
