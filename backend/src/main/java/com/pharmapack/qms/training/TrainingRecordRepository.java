package com.pharmapack.qms.training;

import org.springframework.data.jpa.repository.*;

import java.util.List;

/** Both lists run from the oldest training to the newest, so the last one of a course is the one that counts. */
public interface TrainingRecordRepository extends JpaRepository<TrainingRecord, Long> {
    @EntityGraph(attributePaths = {"session", "session.course", "session.trainer", "employee"})
    @Query("select r from TrainingRecord r order by r.session.trainedOn, r.id")
    List<TrainingRecord> findAllInOrder();

    @EntityGraph(attributePaths = {"session", "session.course"})
    @Query("select r from TrainingRecord r where r.employee.id = :employeeId order by r.session.trainedOn, r.id")
    List<TrainingRecord> findByEmployeeInOrder(@org.springframework.data.repository.query.Param("employeeId") Long employeeId);
}
