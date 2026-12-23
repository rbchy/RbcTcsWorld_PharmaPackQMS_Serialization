package com.pharmapack.qms.handover;

import com.pharmapack.qms.auth.User;
import com.pharmapack.qms.production.ProductionRun;
import com.pharmapack.qms.workforce.Shift;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "shift_handovers")
@Getter @Setter @NoArgsConstructor
public class ShiftHandover {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "production_run_id", nullable = false)
    private ProductionRun productionRun;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "from_shift_id", nullable = false)
    private Shift fromShift;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "to_shift_id", nullable = false)
    private Shift toShift;

    /** Totals of the outgoing shift only, added up by the server. */
    @Column(name = "quantity_produced", nullable = false)
    private BigDecimal quantityProduced;
    @Column(name = "quantity_good", nullable = false)
    private BigDecimal quantityGood;
    @Column(name = "quantity_reject", nullable = false)
    private BigDecimal quantityReject;

    /** The last production entry in these totals; the next shift is counted from here. 0 = no entry yet. */
    @Column(name = "last_entry_id", nullable = false)
    private Long lastEntryId;

    /** The last shipper number at handover; the next shift starts at this number + 1. Null without a packing plan. */
    @Column(name = "last_shipper_number")
    private Long lastShipperNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "equipment_condition", nullable = false)
    private EquipmentCondition equipmentCondition;

    @Column(name = "open_issues", nullable = false)
    private String openIssues;

    private String instructions;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private HandoverStatus status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "handed_over_by", nullable = false)
    private User handedOverBy;

    @Column(name = "handed_over_at", nullable = false)
    private LocalDateTime handedOverAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "accepted_by")
    private User acceptedBy;

    @Column(name = "accepted_at")
    private LocalDateTime acceptedAt;

    @Column(name = "acceptance_remarks")
    private String acceptanceRemarks;
}
