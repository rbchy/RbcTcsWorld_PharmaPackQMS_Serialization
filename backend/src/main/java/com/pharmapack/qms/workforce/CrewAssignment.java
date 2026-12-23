package com.pharmapack.qms.workforce;

import com.pharmapack.qms.batch.Batch;
import com.pharmapack.qms.master.PackagingLine;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/** Who worked on a batch: line, shift, duty and overtime for one employee on one day. */
@Entity
@Table(name = "crew_assignments")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CrewAssignment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private Batch batch;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "line_id", nullable = false)
    private PackagingLine line;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shift_id", nullable = false)
    private Shift shift;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;
    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;
    @Column(nullable = false)
    private String duty;
    @Column(name = "overtime_minutes", nullable = false)
    private Integer overtimeMinutes;
}
