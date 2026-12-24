package com.pharmapack.qms.clearance;

import com.pharmapack.qms.auth.User;
import com.pharmapack.qms.batch.Batch;
import com.pharmapack.qms.master.PackagingLine;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "line_clearances")
@Getter @Setter @NoArgsConstructor
public class LineClearance {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private Batch batch;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "line_id", nullable = false)
    private PackagingLine line;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "performed_by")
    private User performedBy;

    @Column(name = "performed_at")
    private LocalDateTime performedAt;

    /** The QA person who approved or rejected it. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by")
    private User decidedBy;

    @Column(name = "approved_at")
    private LocalDateTime decidedAt;

    @Enumerated(EnumType.STRING)
    private ClearanceStatus status;

    private String comments;

    /** The verified cleaning it rests on; null for clearances from before the cleaning log existed. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cleaning_id")
    private com.pharmapack.qms.cleaning.LineCleaning cleaning;

    @OneToMany(mappedBy = "clearance", cascade = CascadeType.ALL)
    @OrderBy("id")
    @org.hibernate.annotations.BatchSize(size = 100) // the list screen reads many clearances at once
    private List<LineClearanceCheck> checks = new ArrayList<>();
}
