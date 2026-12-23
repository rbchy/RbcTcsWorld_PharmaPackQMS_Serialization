package com.pharmapack.qms.workforce;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "employees")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Employee {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "employee_code", nullable = false, unique = true)
    private String employeeCode;
    @Column(name = "full_name", nullable = false)
    private String fullName;
    @Column(name = "job_role", nullable = false)
    private String jobRole;
    @Column(nullable = false)
    @Builder.Default
    private String status = "ACTIVE";
}
