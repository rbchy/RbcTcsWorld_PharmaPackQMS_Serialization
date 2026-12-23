package com.pharmapack.qms.closing;

import com.pharmapack.qms.auth.User;
import com.pharmapack.qms.batch.Batch;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "lot_closings")
@Getter @Setter @NoArgsConstructor
public class LotClosing {
    public static final String CLOSED = "CLOSED";
    public static final String REOPENED = "REOPENED";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private Batch batch;

    /** Units brought to the line. */
    @Column(name = "starting_quantity", nullable = false)
    private BigDecimal startingQuantity;
    /** Units taken back unpacked. */
    @Column(name = "unused_quantity", nullable = false)
    private BigDecimal unusedQuantity;
    @Column(name = "good_quantity", nullable = false)
    private BigDecimal goodQuantity;
    @Column(name = "reject_quantity", nullable = false)
    private BigDecimal rejectQuantity;
    @Column(nullable = false)
    private BigDecimal variance;

    @Column(name = "yield_percent", nullable = false)
    private BigDecimal yieldPercent;
    /** The limits that applied on the day of closing. */
    @Column(name = "yield_min", nullable = false)
    private BigDecimal yieldMin;
    @Column(name = "yield_max", nullable = false)
    private BigDecimal yieldMax;
    /** PASS or FAIL */
    @Column(name = "yield_result", nullable = false)
    private String yieldResult;

    /** Units in good shippers; null without a packing plan. */
    @Column(name = "packed_units")
    private Long packedUnits;

    private String explanation;

    @Column(nullable = false)
    private String status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "closed_by", nullable = false)
    private User closedBy;

    @Column(name = "closed_at", nullable = false)
    private LocalDateTime closedAt;
}
