package com.pharmapack.qms.pmc;

import com.pharmapack.qms.batch.Batch;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "material_reconciliations")
@Getter @Setter @NoArgsConstructor
public class MaterialReconciliation {
    public static final String RECONCILED = "RECONCILED";
    public static final String INVESTIGATION_REQUIRED = "INVESTIGATION_REQUIRED";
    /** Material moved after the calculation, so the figures no longer describe the batch. */
    public static final String RECALCULATION_REQUIRED = "RECALCULATION_REQUIRED";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private Batch batch;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "material_lot_id", nullable = false)
    private MaterialLot materialLot;

    @Column(name = "issued_quantity", nullable = false)
    private BigDecimal issuedQuantity;
    @Column(name = "returned_quantity", nullable = false)
    private BigDecimal returnedQuantity;
    @Column(name = "used_quantity", nullable = false)
    private BigDecimal usedQuantity;
    @Column(name = "rejected_quantity", nullable = false)
    private BigDecimal rejectedQuantity;
    @Column(nullable = false)
    private BigDecimal variance;
    @Column(nullable = false)
    private String status;
    @Column(name = "calculated_by")
    private Long calculatedBy;
    @Column(name = "calculated_at", nullable = false)
    private LocalDateTime calculatedAt;
    private String remarks;
}
