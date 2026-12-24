package com.pharmapack.qms.cleaning;

import com.pharmapack.qms.auth.User;
import com.pharmapack.qms.master.Equipment;
import com.pharmapack.qms.master.PackagingLine;
import com.pharmapack.qms.production.ProductionRun;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "line_cleanings")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LineCleaning {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "line_id", nullable = false)
    private PackagingLine line;
    /** null: the whole line. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id")
    private Equipment equipment;
    /** What ran last before the cleaning; null when the line had never run. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "last_run_id")
    private ProductionRun lastRun;
    @Enumerated(EnumType.STRING)
    @Column(name = "cleaning_type", nullable = false)
    private CleaningType type;
    @Column(nullable = false)
    private String method;
    private String remarks;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CleaningStatus status;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cleaned_by", nullable = false)
    private User cleanedBy;
    @Column(name = "cleaned_at", nullable = false)
    private LocalDateTime cleanedAt;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verified_by")
    private User verifiedBy;
    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;
    @Column(name = "verification_reason")
    private String verificationReason;
}
