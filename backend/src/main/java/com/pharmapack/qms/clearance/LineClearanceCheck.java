package com.pharmapack.qms.clearance;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "line_clearance_checks")
@Getter @Setter @NoArgsConstructor
public class LineClearanceCheck {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "line_clearance_id", nullable = false)
    private LineClearance clearance;

    @Column(name = "check_code", nullable = false)
    private String checkCode;

    /** The wording that was answered, kept even if the checklist changes later. */
    @Column(name = "check_description", nullable = false)
    private String checkDescription;

    @Enumerated(EnumType.STRING)
    private CheckResult result;

    @Column(name = "evidence_reference")
    private String evidenceReference;

    private String remarks;
}
