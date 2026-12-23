package com.pharmapack.qms.shipper;

import com.pharmapack.qms.auth.User;
import com.pharmapack.qms.production.ProductionRun;
import com.pharmapack.qms.workforce.Shift;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** What was packed between two checkpoints of a shift. */
@Entity
@Table(name = "shipper_logs")
@Getter @Setter @NoArgsConstructor
public class ShipperLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shipper_plan_id", nullable = false)
    private ShipperPlan plan;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "production_run_id", nullable = false)
    private ProductionRun productionRun;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shift_id", nullable = false)
    private Shift shift;

    /** The day the shift started; a night shift keeps it after midnight. */
    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Column(name = "checkpoint_hour", nullable = false)
    private Integer checkpointHour;

    @Column(name = "hours_worked", nullable = false)
    private BigDecimal hoursWorked;

    @Column(name = "first_number", nullable = false)
    private Long firstNumber;

    @Column(name = "last_number", nullable = false)
    private Long lastNumber;

    /** Shippers whose number was used but that are not good stock, for example damaged ones. */
    @Column(nullable = false)
    private Integer voided;

    @Column(name = "standard_quantity", nullable = false)
    private BigDecimal standardQuantity;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recorded_by", nullable = false)
    private User recordedBy;

    @Column(name = "recorded_at", nullable = false)
    private LocalDateTime recordedAt;

    private String remarks;

    public long goodShippers() { return lastNumber - firstNumber + 1 - voided; }

    /** Same shift on the same day in the same run. */
    boolean samePeriod(ProductionRun run, Shift s, LocalDate day) {
        return productionRun.getId().equals(run.getId()) && shift.getId().equals(s.getId()) && workDate.equals(day);
    }
}
