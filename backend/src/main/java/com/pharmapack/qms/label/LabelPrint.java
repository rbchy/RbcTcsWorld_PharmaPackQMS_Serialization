package com.pharmapack.qms.label;

import com.pharmapack.qms.auth.User;
import com.pharmapack.qms.batch.Batch;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** One request for labels. Rows are only ever added, never changed. */
@Entity
@Table(name = "label_prints")
@Getter @Setter @NoArgsConstructor
public class LabelPrint {
    public enum Type { SHIPPER, PALLET }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private Batch batch;

    @Enumerated(EnumType.STRING)
    @Column(name = "label_type", nullable = false)
    private Type type;

    @Column(name = "first_number", nullable = false)
    private Long firstNumber;

    @Column(name = "last_number", nullable = false)
    private Long lastNumber;

    /** The quantity printed on each label. */
    @Column(name = "units_each", nullable = false)
    private Long unitsEach;

    @Column(nullable = false)
    private Integer copies;

    @Column(nullable = false)
    private boolean reprint;

    private String reason;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "printed_by", nullable = false)
    private User printedBy;

    @Column(name = "printed_at", nullable = false)
    private LocalDateTime printedAt;

    boolean covers(long number) { return firstNumber <= number && number <= lastNumber; }
}
