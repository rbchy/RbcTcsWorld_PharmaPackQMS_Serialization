package com.pharmapack.qms.clearance;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.cleaning.*;
import com.pharmapack.qms.esignature.SignatureService;
import com.pharmapack.qms.master.*;
import com.pharmapack.qms.production.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

import static com.pharmapack.qms.common.Checks.conflict;
import static com.pharmapack.qms.common.Checks.required;

/**
 * Line clearance: the packaging team answers the checklist, a second person from QA approves it with an e-signature,
 * and only then can production start for that batch on that line.
 */
@Service
public class LineClearanceService {

    private final LineClearanceRepository clearances;
    private final BatchRepository batches;
    private final LineRepository lines;
    private final ProductionRunRepository runs;
    private final UserRepository users;
    private final AuditTrailService audit;
    private final SignatureService signatures;
    private final CleaningService cleaning;

    public LineClearanceService(LineClearanceRepository clearances, BatchRepository batches, LineRepository lines,
                                ProductionRunRepository runs, UserRepository users, AuditTrailService audit, SignatureService signatures,
                                CleaningService cleaning) {
        this.clearances = clearances;
        this.batches = batches;
        this.lines = lines;
        this.runs = runs;
        this.users = users;
        this.audit = audit;
        this.signatures = signatures;
        this.cleaning = cleaning;
    }

    public record Answer(ClearanceCheckItem code, CheckResult result, String evidence, String remarks) {}
    public record Perform(Long batchId, Long lineId, List<Answer> checks, String comments) {}
    public enum Decision { APPROVE, REJECT }
    public record Decide(Decision decision, String reason) {}

    @Transactional(readOnly = true)
    public List<LineClearanceResponse> list(Long batchId) {
        var rows = batchId == null ? clearances.findTop100ByOrderByIdDesc() : clearances.findByBatchIdOrderByIdAsc(batchId);
        return rows.stream().map(LineClearanceResponse::from).toList();
    }

    @Transactional
    public LineClearanceResponse perform(Perform x) {
        Batch batch = batches.findById(required(x.batchId(), "batchId")).orElseThrow(() -> new IllegalArgumentException("Batch not found"));
        PackagingLine line = lines.findForUpdate(required(x.lineId(), "lineId")).orElseThrow(() -> new IllegalArgumentException("Packaging line not found"));
        runs.findFirstByLineIdAndStatus(line.getId(), ProductionRun.IN_PROGRESS).ifPresent(r -> { throw conflict(ProductionRun.stillRunning(r)); });
        requireOpen(batch);
        Map<ClearanceCheckItem, Answer> answers = completeAnswers(x.checks());
        LineCleaning cleaned = cleaning.requireReady(batch, line);

        LineClearance c = new LineClearance();
        c.setBatch(batch);
        c.setLine(line);
        c.setPerformedBy(currentUser());
        c.setPerformedAt(LocalDateTime.now());
        c.setComments(x.comments());
        c.setCleaning(cleaned);
        boolean failed = answers.values().stream().anyMatch(a -> a.result() == CheckResult.FAIL);
        c.setStatus(failed ? ClearanceStatus.FAILED : ClearanceStatus.PENDING);
        answers.forEach((item, a) -> {
            LineClearanceCheck k = new LineClearanceCheck();
            k.setClearance(c);
            k.setCheckCode(item.name());
            k.setCheckDescription(item.description());
            k.setResult(a.result());
            k.setEvidenceReference(a.evidence());
            k.setRemarks(a.remarks());
            c.getChecks().add(k);
        });
        LineClearance saved = clearances.save(c);
        audit.log("CREATE", "LineClearance", saved.getId(), "status", null, saved.getStatus());
        return LineClearanceResponse.from(saved);
    }

    @Transactional
    public LineClearanceResponse decide(Long id, Decide x) {
        CurrentUser.requireAnyRole("QA", "ADMIN");
        required(x.decision(), "decision");
        required(x.reason(), "reason");
        LineClearance c = clearances.findById(id).orElseThrow(() -> new IllegalArgumentException("Line clearance not found: " + id));
        if (c.getStatus() != ClearanceStatus.PENDING) throw conflict("This line clearance is already " + c.getStatus());
        User qa = currentUser();
        if (c.getPerformedBy() != null && c.getPerformedBy().getId().equals(qa.getId())) {
            throw conflict("A second person must decide: you performed this line clearance yourself");
        }
        ClearanceStatus status = x.decision() == Decision.APPROVE ? ClearanceStatus.APPROVED : ClearanceStatus.REJECTED;
        if (status == ClearanceStatus.APPROVED) {
            requireOpen(c.getBatch());
            if (!isLatestOnLine(c)) throw conflict("A newer clearance exists for line " + c.getLine().getLineCode() + "; this one is out of date");
            c.setCleaning(cleaning.requireReady(c.getBatch(), c.getLine()));
        }
        c.setStatus(status);
        c.setDecidedBy(qa);
        c.setDecidedAt(LocalDateTime.now());
        clearances.save(c);
        signatures.sign("LineClearance", id, x.decision().name(), x.reason());
        audit.log("STATUS_CHANGE", "LineClearance", id, "status", ClearanceStatus.PENDING, status);
        return LineClearanceResponse.from(c);
    }

    /**
     * Gate for starting production. The latest clearance of the line must be an approved one for this batch: as soon as
     * the line is cleared for another batch, or cleared again without approval, the earlier approval no longer counts.
     */
    @Transactional(readOnly = true)
    public void requireCleared(Batch batch, PackagingLine line) {
        requireOpen(batch);
        LineClearance latest = clearances.findFirstByLineIdOrderByIdDesc(line.getId()).orElse(null);
        String where = "line " + line.getLineCode() + " for batch " + batch.getBatchNumber();
        if (latest == null) throw conflict("No line clearance: clear " + where + " first");
        if (!latest.getBatch().getId().equals(batch.getId())) {
            throw conflict("Line " + line.getLineCode() + " was last cleared for batch " + latest.getBatch().getBatchNumber() + "; clear " + where + " first");
        }
        if (latest.getStatus() != ClearanceStatus.APPROVED) {
            throw conflict("The line clearance of " + where + " is " + latest.getStatus() + "; QA must approve it before production starts");
        }
        cleaning.requireContained(batch.getProduct(), line);   // the class may have changed since the approval
    }

    // ------------------------------------------------------------------ helpers

    /** Every item exactly once, in checklist order; FAIL and NA need an explanation. */
    private static Map<ClearanceCheckItem, Answer> completeAnswers(List<Answer> given) {
        Map<ClearanceCheckItem, Answer> answers = new EnumMap<>(ClearanceCheckItem.class);
        for (Answer a : required(given, "checks")) {
            if (a == null || a.code() == null || a.result() == null) throw new IllegalArgumentException("Every check needs a code and a result");
            if (answers.put(a.code(), a) != null) throw new IllegalArgumentException("Check " + a.code() + " is answered twice");
            if (a.result() != CheckResult.PASS && (a.remarks() == null || a.remarks().isBlank())) {
                throw new IllegalArgumentException("Remarks are required when '" + a.code().description() + "' is " + a.result());
            }
        }
        for (ClearanceCheckItem item : ClearanceCheckItem.values()) {
            if (!answers.containsKey(item)) throw new IllegalArgumentException("Not answered: " + item.description());
        }
        return answers;
    }

    private boolean isLatestOnLine(LineClearance c) {
        return clearances.findFirstByLineIdOrderByIdDesc(c.getLine().getId()).map(l -> l.getId().equals(c.getId())).orElse(false);
    }

    private static void requireOpen(Batch b) {
        if (b.getBatchStatus() != null && b.getBatchStatus().isClosed()) {
            throw conflict("Batch " + b.getBatchNumber() + " is " + b.getBatchStatus() + "; it cannot go on a line");
        }
    }

    private User currentUser() {
        Long id = CurrentUser.id();
        if (id == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        return users.findById(id).orElseThrow(() -> new IllegalArgumentException("User not found"));
    }
}
