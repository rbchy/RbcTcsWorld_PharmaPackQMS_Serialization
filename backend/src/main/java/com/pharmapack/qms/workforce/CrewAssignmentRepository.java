package com.pharmapack.qms.workforce;

import org.springframework.data.jpa.repository.*;

import java.time.LocalDate;
import java.util.List;

public interface CrewAssignmentRepository extends JpaRepository<CrewAssignment, Long> {
    @EntityGraph(attributePaths = {"batch", "line", "shift", "employee"})
    List<CrewAssignment> findAllByOrderByIdDesc();

    @EntityGraph(attributePaths = {"batch", "line", "shift", "employee"})
    List<CrewAssignment> findByBatchIdOrderByIdAsc(Long batchId);

    @EntityGraph(attributePaths = "shift")
    List<CrewAssignment> findByEmployeeIdAndWorkDate(Long employeeId, LocalDate workDate);
}
