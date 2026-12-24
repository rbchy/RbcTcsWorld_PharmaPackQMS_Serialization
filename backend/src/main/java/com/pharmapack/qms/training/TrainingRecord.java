package com.pharmapack.qms.training;

import com.pharmapack.qms.workforce.Employee;
import jakarta.persistence.*;
import lombok.*;

/** One person in a training session. */
@Entity
@Table(name = "training_records")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TrainingRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private TrainingSession session;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;
}
