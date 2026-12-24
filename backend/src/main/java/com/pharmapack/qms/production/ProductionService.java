package com.pharmapack.qms.production;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.clearance.LineClearanceService;
import com.pharmapack.qms.handover.*;
import com.pharmapack.qms.ipc.HourlyCheckRule;
import com.pharmapack.qms.master.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static com.pharmapack.qms.common.Checks.conflict;
import static com.pharmapack.qms.common.Checks.required;

/** A production run: started on a cleared line, filled with entries, and finished before the line is used for anything else. */
@Service
public class ProductionService {

    private final ProductionRunRepository runs;
    private final ProductionEntryRepository entries;
    private final BatchRepository batches;
    private final LineRepository lines;
    private final EquipmentRepository equipment;
    private final ShiftHandoverRepository handovers;
    private final LineClearanceService clearance;
    private final HourlyCheckRule hourlyCheck;
    private final AuditTrailService audit;

    public ProductionService(ProductionRunRepository runs, ProductionEntryRepository entries, BatchRepository batches,
                             LineRepository lines, EquipmentRepository equipment, ShiftHandoverRepository handovers,
                             LineClearanceService clearance, HourlyCheckRule hourlyCheck, AuditTrailService audit) {
        this.runs = runs;
        this.entries = entries;
        this.batches = batches;
        this.lines = lines;
        this.equipment = equipment;
        this.handovers = handovers;
        this.clearance = clearance;
        this.hourlyCheck = hourlyCheck;
        this.audit = audit;
    }

    public record RunCreate(Long batchId, Long lineId, Long equipmentId) {}
    public record EntryCreate(Long runId, BigDecimal produced, BigDecimal good, BigDecimal reject, Long operatorId, String remarks) {}
    public record Finish(String remarks) {}

    @Transactional(readOnly = true)
    public List<ProductionRunResponse> runs() {
        return runs.findAllWithRefs().stream().map(ProductionRunResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<ProductionEntryResponse> entries(Long runId) {
        return entries.findByProductionRunIdOrderByEntryTimeAsc(runId).stream().map(ProductionEntryResponse::from).toList();
    }

    @Transactional
    public ProductionRunResponse start(RunCreate x) {
        Batch batch = batches.findById(required(x.batchId(), "batchId")).orElseThrow(() -> new IllegalArgumentException("Batch not found"));
        PackagingLine line = lines.findForUpdate(required(x.lineId(), "lineId")).orElseThrow(() -> new IllegalArgumentException("Packaging line not found"));
        Equipment machine = x.equipmentId() == null ? null
                : equipment.findById(x.equipmentId()).orElseThrow(() -> new IllegalArgumentException("Equipment not found"));
        runs.findFirstByLineIdAndStatus(line.getId(), ProductionRun.IN_PROGRESS).ifPresent(r -> { throw conflict(ProductionRun.stillRunning(r)); });
        clearance.requireCleared(batch, line);
        ProductionRun saved = runs.save(ProductionRun.builder().batch(batch).line(line).equipment(machine)
                .startedAt(LocalDateTime.now()).status(ProductionRun.IN_PROGRESS).build());
        audit.log("CREATE", "ProductionRun", saved.getId(), "line", null, line.getLineCode());
        return ProductionRunResponse.from(saved);
    }

    @Transactional
    public ProductionEntryResponse record(EntryCreate x) {
        if (x.produced() == null || x.good() == null || x.reject() == null
                || x.produced().signum() < 0 || x.good().signum() < 0 || x.reject().signum() < 0) {
            throw new IllegalArgumentException("Production quantities must be non-negative");
        }
        if (x.good().add(x.reject()).compareTo(x.produced()) > 0) throw new IllegalArgumentException("Good + Reject cannot exceed Produced");
        ProductionRun run = requireActive(x.runId());
        hourlyCheck.requirePassed(run);
        hourlyCheck.requireInTime(run);
        ProductionEntry e = new ProductionEntry();
        e.setProductionRun(run);
        e.setEntryTime(LocalDateTime.now());
        e.setQuantityProduced(x.produced());
        e.setQuantityGood(x.good());
        e.setQuantityReject(x.reject());
        e.setOperatorId(x.operatorId());
        e.setRemarks(x.remarks());
        ProductionEntry saved = entries.save(e);
        audit.log("CREATE", "ProductionEntry", saved.getId(), "quantityGood", null, x.good());
        return ProductionEntryResponse.from(saved);
    }

    @Transactional
    public ProductionRunResponse finish(Long runId, Finish x) {
        ProductionRun run = requireActive(runId);
        if (entries.existsByProductionRunId(runId)) hourlyCheck.requireInTime(run);
        else if (x.remarks() == null || x.remarks().isBlank()) throw new IllegalArgumentException("Remarks are required to finish a run without any production entry");
        run.setStatus(ProductionRun.COMPLETED);
        run.setEndedAt(LocalDateTime.now());
        runs.save(run);
        audit.log("STATUS_CHANGE", "ProductionRun", runId, "status", ProductionRun.IN_PROGRESS,
                x.remarks() == null || x.remarks().isBlank() ? ProductionRun.COMPLETED : ProductionRun.COMPLETED + ": " + x.remarks());
        return ProductionRunResponse.from(run);
    }

    /** The run, locked, if work may go on: still running and not waiting for the next shift to accept it. */
    @Transactional
    public ProductionRun requireActive(Long runId) {
        ProductionRun run = runs.findForUpdate(required(runId, "runId")).orElseThrow(() -> new IllegalArgumentException("Production run not found"));
        if (!ProductionRun.IN_PROGRESS.equals(run.getStatus())) throw conflict("Production run #" + runId + " is " + run.getStatus());
        if (handovers.existsByProductionRunIdAndStatus(runId, HandoverStatus.PENDING)) {
            throw conflict("Production run #" + runId + " waits for the next shift to accept the handover");
        }
        return run;
    }
}
