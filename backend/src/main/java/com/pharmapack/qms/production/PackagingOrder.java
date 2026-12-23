package com.pharmapack.qms.production;

import com.pharmapack.qms.batch.Batch;
import com.pharmapack.qms.master.PackagingLine;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "packaging_orders")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PackagingOrder {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "order_number", unique = true)
    private String orderNumber;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private Batch batch;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "line_id", nullable = false)
    private PackagingLine line;
    @Column(name = "planned_quantity", nullable = false)
    private BigDecimal plannedQuantity;
    private LocalDateTime scheduledStart;
    private LocalDateTime scheduledEnd;
    @Builder.Default
    private String status = "PLANNED";
}
