package com.pharmapack.qms.ipc;

import com.pharmapack.qms.auth.User;
import com.pharmapack.qms.production.ProductionRun;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Seal, print and count, looked at together at one moment of a run. */
@Entity
@Table(name = "in_process_checks")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class InProcessCheck {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "production_run_id", nullable = false)
    private ProductionRun productionRun;
    @Column(name = "seal_ok", nullable = false)
    private boolean sealOk;
    @Column(name = "print_ok", nullable = false)
    private boolean printOk;
    @Column(name = "expected_count", nullable = false)
    private int expectedCount;
    @Column(name = "actual_count", nullable = false)
    private int actualCount;
    @Column(nullable = false)
    private boolean passed;
    /** Beyond the hour and its grace; 0 when it was in time. */
    @Column(name = "minutes_late", nullable = false)
    private int minutesLate;
    private String remarks;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "checked_by", nullable = false)
    private User checkedBy;
    @Column(name = "checked_at", nullable = false)
    private LocalDateTime checkedAt;
}
