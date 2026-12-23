package com.pharmapack.qms.pmc;

import com.pharmapack.qms.master.Material;
import com.pharmapack.qms.supplier.Supplier;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "material_lots")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class MaterialLot {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "material_id", nullable = false)
    private Material material;

    @Column(name = "lot_number", nullable = false)
    private String lotNumber;

    /** Supplier name as received, kept even if the supplier master changes later. */
    @Column(name = "supplier")
    private String supplierName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supplier_id")
    private Supplier supplier;

    /** Balance still in the store: received - issued + returned. */
    @Column(nullable = false)
    private BigDecimal quantity;

    @Column(name = "received_quantity", nullable = false)
    private BigDecimal receivedQuantity;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LotStatus status;

    @Column(name = "received_at")
    private LocalDateTime receivedAt;

    @Column(name = "received_by")
    private Long receivedBy;
}
