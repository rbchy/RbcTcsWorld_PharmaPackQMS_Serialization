package com.pharmapack.qms.shipper;

import com.pharmapack.qms.batch.Batch;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "shipper_plans")
@Getter @Setter @NoArgsConstructor
public class ShipperPlan {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private Batch batch;

    @Column(name = "units_per_carton", nullable = false)
    private Integer unitsPerCarton;

    /** All cartons in a full shipper; bundles in between are already multiplied in. */
    @Column(name = "cartons_per_shipper", nullable = false)
    private Integer cartonsPerShipper;

    @Column(name = "first_shipper_number", nullable = false)
    private Long firstShipperNumber;

    /** Standard output, in shippers per hour. */
    @Column(name = "standard_per_hour", nullable = false)
    private BigDecimal standardPerHour;
}
