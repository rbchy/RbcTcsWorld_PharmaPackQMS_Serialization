package com.pharmapack.qms.training;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "training_courses")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TrainingCourse {
    static final String ACTIVE = "ACTIVE", INACTIVE = "INACTIVE";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "course_code", nullable = false, unique = true)
    private String courseCode;
    @Column(name = "course_name", nullable = false)
    private String courseName;
    @Column(name = "valid_months", nullable = false)
    private int validMonths;
    /** Needed for products of this OEB class or higher; null: for every product. */
    @Column(name = "min_oeb")
    private Integer minOeb;
    @Column(nullable = false)
    private String status;

    boolean neededFor(int oeb) { return minOeb == null || oeb >= minOeb; }
}
