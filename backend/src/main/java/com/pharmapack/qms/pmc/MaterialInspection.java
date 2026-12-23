package com.pharmapack.qms.pmc;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "material_inspections")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class MaterialInspection {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "material_lot_id", nullable = false)
    private MaterialLot materialLot;

    @Column(name = "inspected_by")
    private Long inspectedBy;

    @Column(name = "inspected_at", nullable = false)
    private LocalDateTime inspectedAt;

    @Column(name = "sample_size", nullable = false)
    private Integer sampleSize;

    @Column(name = "defects_found", nullable = false)
    private Integer defectsFound;

    /** Certificate of analysis / conformance checked against the delivery. */
    @Column(name = "coa_verified", nullable = false)
    private boolean coaVerified;

    /** PASS or FAIL */
    @Column(nullable = false)
    private String result;

    private String remarks;
}
