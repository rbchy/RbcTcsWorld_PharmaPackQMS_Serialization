package com.pharmapack.qms.batchrecord;

import com.pharmapack.qms.aql.AqlInspectionResponse;
import com.pharmapack.qms.batch.BatchStatus;
import com.pharmapack.qms.batchrecord.BatchRecord.*;
import com.pharmapack.qms.capa.CapaActionResponse;
import com.pharmapack.qms.clearance.ClearanceStatus;
import com.pharmapack.qms.clearance.LineClearanceResponse;
import com.pharmapack.qms.closing.*;
import com.pharmapack.qms.deviation.DeviationResponse;
import com.pharmapack.qms.ipc.InProcessCheckResponse;
import com.pharmapack.qms.pmc.PmcResponses;
import com.pharmapack.qms.pmc.TransactionType;
import com.pharmapack.qms.production.ProductionRun;
import com.pharmapack.qms.qa.QAReviewResponse;
import com.pharmapack.qms.reconciliation.ReconciliationResponse;
import com.pharmapack.qms.serialization.SerialCount;
import com.pharmapack.qms.shipper.ShipperTracking;

import java.time.LocalDateTime;
import java.util.*;

/**
 * The release checklist. Pure function of what is in the batch record, so every rule can be unit tested.
 * Lists arrive oldest first: a later inspection or review replaces an earlier one.
 */
public final class ReleaseReadiness {

    /** A UNIT in one of these states has a finished history; anything else is still in process. */
    private static final Set<String> FINISHED_UNIT = Set.of("COMMISSIONED", "AGGREGATED", "DECOMMISSIONED", "SHIPPED");

    private ReleaseReadiness() {}

    public record Input(BatchStatus batchStatus, List<LineClearanceResponse> clearances, Production production, List<InProcessCheckResponse> inProcess, ShipperTracking shippers, List<PmcResponses.Movement> materials,
                        List<PmcResponses.Reconciled> materialReconciliations, List<AqlInspectionResponse> aql,
                        ReconciliationResponse reconciliation, LotClosingResponse.Closing lotClosing, List<DeviationResponse> deviations,
                        List<CapaActionResponse> capas, List<QAReviewResponse> qaReviews, List<SerialCount> serials) {}

    public static Readiness evaluate(Input in) {
        List<Check> checks = List.of(status(in), lineClearance(in), production(in), inProcess(in), shippers(in), materials(in), aql(in), reconciliation(in), lotClosing(in),
                qualityEvents(in), serialization(in), qaReview(in));
        return new Readiness(checks.stream().noneMatch(c -> c.status() == CheckStatus.FAIL), checks);
    }

    private static Check status(Input in) {
        boolean ok = in.batchStatus() != BatchStatus.HOLD && in.batchStatus() != BatchStatus.REJECTED && in.batchStatus() != BatchStatus.RELEASED;
        return check("BATCH_STATUS", "Batch is open for release", ok, "Status is " + in.batchStatus());
    }

    /** Every line the batch ran on needs an approved clearance for this batch. */
    private static Check lineClearance(Input in) {
        Map<Long, String> used = new LinkedHashMap<>();
        in.production().runs().stream().filter(r -> r.lineId() != null).forEach(r -> used.put(r.lineId(), r.lineCode()));
        if (used.isEmpty()) return new Check("LINE_CLEARANCE", "Line clearance approved", CheckStatus.NOT_APPLICABLE, "Production has not started");
        Set<Long> approved = new HashSet<>();
        in.clearances().stream().filter(c -> c.status() == ClearanceStatus.APPROVED).forEach(c -> approved.add(c.lineId()));
        List<String> open = used.entrySet().stream().filter(e -> !approved.contains(e.getKey())).map(Map.Entry::getValue).toList();
        return check("LINE_CLEARANCE", "Line clearance approved", open.isEmpty(),
                open.isEmpty() ? "Approved for " + String.join(", ", used.values()) : "Not approved for " + String.join(", ", open));
    }

    private static Check production(Input in) {
        List<String> running = in.production().runs().stream().filter(r -> ProductionRun.IN_PROGRESS.equals(r.status())).map(r -> "#" + r.id()).toList();
        if (!running.isEmpty()) return check("PRODUCTION", "Production finished", false, "Still running: " + String.join(", ", running));
        boolean ok = in.production().good().signum() > 0;
        return check("PRODUCTION", "Production finished", ok,
                ok ? in.production().entries().size() + " production entries" : "No good quantity recorded");
    }

    /** Every run that made something was checked, ended on a good check, and a failed check has its deviation. */
    private static Check inProcess(Input in) {
        String code = "IN_PROCESS", label = "In-process checks passed";
        Set<Long> made = new HashSet<>();
        in.production().entries().forEach(e -> made.add(e.productionRunId()));
        Map<Long, String> last = new HashMap<>();
        in.inProcess().forEach(c -> last.put(c.runId(), c.result()));
        List<Long> runs = in.production().runs().stream().filter(r -> r.ipcRequired() && made.contains(r.id())).map(r -> r.id()).toList();
        if (runs.isEmpty()) return new Check(code, label, CheckStatus.NOT_APPLICABLE, "No run that needs hourly checks");
        List<String> open = runs.stream().filter(r -> !"PASS".equals(last.get(r))).map(r -> "#" + r + (last.containsKey(r) ? " ended on a failed check" : " was never checked")).toList();
        if (!open.isEmpty()) return check(code, label, false, "Run " + String.join(", run ", open));
        long failed = in.inProcess().stream().filter(c -> !"PASS".equals(c.result())).count(), late = in.inProcess().stream().filter(c -> c.minutesLate() > 0).count();
        boolean uncovered = failed > 0 && in.deviations().isEmpty();
        return check(code, label, !uncovered, in.inProcess().size() + " check(s), " + failed + " failed, " + late + " late"
                + (uncovered ? "; no deviation recorded" : failed > 0 ? "; covered by a deviation" : ""));
    }

    /** Applies only to a batch with a packing plan. */
    private static Check shippers(Input in) {
        if (in.shippers().plan() == null) return new Check("SHIPPERS", "Shippers logged", CheckStatus.NOT_APPLICABLE, "This batch has no packing plan");
        return check("SHIPPERS", "Shippers logged", in.shippers().goodShippers() > 0,
                in.shippers().goodShippers() + " of " + in.shippers().plannedShippers() + " planned shippers, " + in.shippers().voided() + " voided");
    }

    private static Check materials(Input in) {
        Map<Long, String> issued = new LinkedHashMap<>();
        in.materials().stream().filter(m -> m.type() == TransactionType.ISSUE).forEach(m -> issued.put(m.lotId(), m.lotNumber()));
        if (issued.isEmpty()) return check("MATERIALS", "Packaging materials reconciled", false, "No material has been issued");
        Set<Long> reconciled = new HashSet<>();
        in.materialReconciliations().stream().filter(r -> "RECONCILED".equals(r.status())).forEach(r -> reconciled.add(r.lotId()));
        List<String> open = issued.entrySet().stream().filter(e -> !reconciled.contains(e.getKey())).map(Map.Entry::getValue).toList();
        return check("MATERIALS", "Packaging materials reconciled", open.isEmpty(),
                open.isEmpty() ? issued.size() + " material lot(s) reconciled" : "Not reconciled: " + String.join(", ", open));
    }

    private static Check aql(Input in) {
        if (in.aql().isEmpty()) return check("AQL", "AQL inspection accepted", false, "No AQL inspection");
        AqlInspectionResponse last = in.aql().getLast();
        return check("AQL", "AQL inspection accepted", "ACCEPT".equals(last.result()), "Latest result is " + last.result());
    }

    private static Check reconciliation(Input in) {
        var r = in.reconciliation();
        return check("RECONCILIATION", "Batch reconciled", r != null && "RECONCILED".equals(r.status()),
                r == null ? "Not calculated" : r.status());
    }

    /** A yield outside its limits needs a deviation; the quality events check makes sure that it is closed. */
    private static Check lotClosing(Input in) {
        var c = in.lotClosing();
        if (c == null || !LotClosing.CLOSED.equals(c.status())) return check("LOT_CLOSING", "Lot closed", false, c == null ? "Not closed" : "Reopened, not closed again");
        boolean pass = "PASS".equals(c.yieldResult());
        return check("LOT_CLOSING", "Lot closed", pass || !in.deviations().isEmpty(), "Yield " + c.yieldPercent() + " %"
                + (pass ? "" : in.deviations().isEmpty() ? ", outside its limits and no deviation recorded" : ", outside its limits, covered by a deviation"));
    }

    private static Check qualityEvents(Input in) {
        long deviations = in.deviations().stream().filter(d -> !"CLOSED".equals(d.status())).count();
        long capas = in.capas().stream().filter(c -> !"CLOSED".equals(c.status())).count();
        return check("QUALITY_EVENTS", "Deviations and CAPA closed", deviations + capas == 0,
                deviations + " open deviation(s), " + capas + " open CAPA action(s)");
    }

    private static Check serialization(Input in) {
        long total = 0, unfinished = 0;
        for (SerialCount c : in.serials()) {
            if (!"UNIT".equals(c.level())) continue;
            total += c.units();
            if (!FINISHED_UNIT.contains(c.status())) unfinished += c.units();
        }
        if (total == 0) return new Check("SERIALIZATION", "Serialized units finished", CheckStatus.NOT_APPLICABLE, "This batch has no serialized units");
        return check("SERIALIZATION", "Serialized units finished", unfinished == 0,
                unfinished == 0 ? total + " unit(s) finished" : unfinished + " of " + total + " unit(s) still in process");
    }

    private static Check qaReview(Input in) {
        var finals = in.qaReviews().stream().filter(q -> "FINAL".equals(q.reviewType())).toList();
        if (finals.isEmpty()) return check("QA_REVIEW", "Final QA review passed", false, "No FINAL review");
        String decision = finals.getLast().decision();
        // A review from before the closing did not see the final figures.
        LocalDateTime reviewed = finals.getLast().reviewDate();
        if (in.lotClosing() != null && reviewed != null && reviewed.isBefore(in.lotClosing().closedAt())) {
            return check("QA_REVIEW", "Final QA review passed", false, "The FINAL review is older than the lot closing");
        }
        return check("QA_REVIEW", "Final QA review passed", "PASS".equals(decision), "Latest FINAL review is " + decision);
    }

    private static Check check(String code, String label, boolean ok, String detail) {
        return new Check(code, label, ok ? CheckStatus.PASS : CheckStatus.FAIL, detail);
    }
}
