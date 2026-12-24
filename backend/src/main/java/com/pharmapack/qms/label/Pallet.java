package com.pharmapack.qms.label;

import com.pharmapack.qms.auth.User;
import com.pharmapack.qms.batch.Batch;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Shippers firstShipper to lastShipper, without the voided ones. */
@Entity
@Table(name = "pallets")
@Getter @Setter @NoArgsConstructor
public class Pallet {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private Batch batch;

    @Column(name = "pallet_number", nullable = false)
    private Integer palletNumber;

    @Column(name = "first_shipper", nullable = false)
    private Long firstShipper;

    @Column(name = "last_shipper", nullable = false)
    private Long lastShipper;

    @Column(nullable = false)
    private Integer voided;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public long shippers() { return lastShipper - firstShipper + 1 - voided; }
}
