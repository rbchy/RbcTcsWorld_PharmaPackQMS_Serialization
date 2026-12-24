package com.pharmapack.qms.production;

import com.pharmapack.qms.batch.Batch;
import com.pharmapack.qms.master.Equipment;
import com.pharmapack.qms.master.PackagingLine;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "production_runs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductionRun {

    public static final String IN_PROGRESS = "IN_PROGRESS";
    public static final String COMPLETED = "COMPLETED";

    /** The refusal shown when a line is needed for something else; reads the lazy batch and line. */
    public static String stillRunning(ProductionRun r) {
        return "Production run #" + r.getId() + " of batch " + r.getBatch().getBatchNumber() + " is still running on line "
                + r.getLine().getLineCode() + "; finish it first";
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "batch_id")
    private Batch batch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "line_id")
    private PackagingLine line;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id")
    private Equipment equipment;

    private LocalDateTime startedAt;

    private LocalDateTime endedAt;

    @Builder.Default
    private String status = "PLANNED";

    /** false only for runs from before the hourly in-process checks existed. */
    @Column(name = "ipc_required", nullable = false)
    @Builder.Default
    private boolean ipcRequired = true;
}
