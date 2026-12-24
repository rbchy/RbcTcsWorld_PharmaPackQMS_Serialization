package com.pharmapack.qms.training;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TrainingCourseRepository extends JpaRepository<TrainingCourse, Long> {
    boolean existsByCourseCode(String courseCode);

    List<TrainingCourse> findByStatusOrderByIdAsc(String status);
}
