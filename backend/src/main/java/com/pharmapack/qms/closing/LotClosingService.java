package com.pharmapack.qms.closing;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.esignature.SignatureService;
import com.pharmapack.qms.pmc.*;
import com.pharmapack.qms.production.*;
import com.pharmapack.qms.reconciliation.*;
import com.pharmapack.qms.shipper.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;

import static com.pharmapack.qms.common.Checks.*;

/**
 * Lot closing ends packaging of a batch. Good and reject come from the production entries; the user adds what was brought
 * to the line and what was taken back. The result is the batch yield and the batch reconciliation, and the batch then takes
 * no more production, material or line clearance until QA reopens it.
 */
@Service
public class LotClosingService {

    private final LotClosingRepository closings;
    private final BatchRepository batches;
    private final BatchService batchService;
    private final ProductionRunRepository runs;
    private final ProductionEntryRepository entries;
    private final PmcService pmc;
    private final ShipperService shippers;
    private final ReconciliationRepository reconciliations;
    private final UserRepository users;
    private final SignatureService signatures;
    private final AuditTrailService audit;
    /** For products without limits of their own. */
    private final BigDecimal generalMin;
    private final BigDecimal generalMax;

    public LotClosingService(LotClosingRepository closings, BatchRepository batches, BatchService batchService, ProductionRunRepository runs,
                             ProductionEntryRepository entries, PmcService pmc, ShipperService shippers, ReconciliationRepository reconciliations,
                             UserRepository users, SignatureService signatures, AuditTrailService audit,
                             @Value("${pharmapack.yield.min-percent}") BigDecimal generalMin, @Value("${pharmapack.yield.max-percent}") BigDecimal generalMax) {
        this.closings = closings;
        this.batches = batches;
        this.batchService = batchService;
        this.runs = runs;
        this.entries = entries;
        this.pmc = pmc;
        this.shippers = shippers;
        this.reconciliations = reconciliations;
        this.users = users;
        this.signatures = signatures;
        this.audit = audit;
        this.generalMin = generalMin;
        this.generalMax = generalMax;
    }

    public record Close(BigDecimal startingQuantity, BigDecimal unusedQuantity, String explanation) {}
    public record Reopen(String reason) {}

    @Transactional(readOnly = true)
    public LotClosingResponse get(Long batchId) {
        Batch batch = batch(batchId);
        List<ProductionEntry> rows = entries.findByProductionRunBatchIdOrderByIdAsc(batchId);
        ShipperTracking packed = shippers.get(batchId);
        LotClosing closing = closings.findByBatchId(batchId).orElse(null);
        return new LotClosingResponse(batchId, batch.getLotSize(), sum(rows, ProductionEntry::getQuantityGood), sum(rows, ProductionEntry::getQuantityReject),
                packed.plan() == null ? null : packed.unitsPacked(), unitsPerShipper(packed), min(batch), max(batch),
                blockers(batch, closing), closing == null ? null : LotClosingResponse.Closing.from(closing));
    }

    @Transactional
    public LotClosingResponse close(Long batchId, Close x) {
        CurrentUser.requireAnyRole("SUPERVISOR", "QA", "ADMIN");
        BigDecimal starting = positive(x.startingQuantity(), "startingQuantity");
        BigDecimal unused = notNegative(x.unusedQuantity(), "unusedQuantity");
        Batch batch = batch(batchId);
        LotClosing closing = closings.findByBatchId(batchId).orElseGet(LotClosing::new);
        List<String> blockers = blockers(batch, closing);
        if (!blockers.isEmpty()) throw conflict("Lot cannot be closed: " + String.join("; ", blockers));

        List<ProductionEntry> rows = entries.findByProductionRunBatchIdOrderByIdAsc(batchId);
        BigDecimal good = sum(rows, ProductionEntry::getQuantityGood);
        BigDecimal reject = sum(rows, ProductionEntry::getQuantityReject);
        LotYield yield = LotYield.of(starting, unused, good, reject, min(batch), max(batch));
        ShipperTracking packed = shippers.get(batchId);
        List<String> unusual = unusual(yield, good, packed);
        if (!unusual.isEmpty() && (x.explanation() == null || x.explanation().isBlank())) {
            throw new IllegalArgumentException("An explanation is required: " + String.join("; ", unusual));
        }

        User user = currentUser();
        LocalDateTime now = LocalDateTime.now();
        closing.setBatch(batch);
        closing.setStartingQuantity(starting);
        closing.setUnusedQuantity(unused);
        closing.setGoodQuantity(good);
        closing.setRejectQuantity(reject);
        closing.setVariance(yield.variance());
        closing.setYieldPercent(yield.percent());
        closing.setYieldMin(min(batch));
        closing.setYieldMax(max(batch));
        closing.setYieldResult(yield.withinLimits() ? "PASS" : "FAIL");
        closing.setPackedUnits(packed.plan() == null ? null : packed.unitsPacked());
        closing.setExplanation(x.explanation());
        closing.setStatus(LotClosing.CLOSED);
        closing.setClosedBy(user);
        closing.setClosedAt(now);
        LotClosing saved = closings.save(closing);

        saveReconciliation(batch, saved, user, now);
        batchService.status(batchId, BatchStatus.PACKAGING_COMPLETED);
        signatures.sign("LotClosing", saved.getId(), "CLOSE", "Yield " + yield.percent() + " %, " + saved.getYieldResult());
        audit.log("CLOSE", "LotClosing", saved.getId(), "yieldPercent", null, yield.percent() + " (" + saved.getYieldResult() + "), variance " + yield.variance().toPlainString());
        return get(batchId);
    }

    /** QA opens a closed lot again to correct it; it must be closed and finally reviewed again before release. */
    @Transactional
    public LotClosingResponse reopen(Long batchId, Reopen x) {
        CurrentUser.requireAnyRole("QA", "ADMIN");
        required(x.reason(), "reason");
        Batch batch = batch(batchId);
        LotClosing closing = closings.findByBatchId(batchId).filter(c -> LotClosing.CLOSED.equals(c.getStatus()))
                .orElseThrow(() -> conflict("This lot is not closed"));
        if (batch.getBatchStatus() == BatchStatus.RELEASED || batch.getBatchStatus() == BatchStatus.REJECTED) {
            throw conflict("Batch " + batch.getBatchNumber() + " is " + batch.getBatchStatus() + "; its lot cannot be reopened");
        }
        closing.setStatus(LotClosing.REOPENED);
        closings.save(closing);
        reconciliations.findByBatchId(batchId).ifPresent(r -> {
            r.setStatus("RECALCULATION_REQUIRED");
            reconciliations.save(r);
        });
        batchService.status(batchId, BatchStatus.PACKAGING_IN_PROGRESS);
        signatures.sign("LotClosing", closing.getId(), "REOPEN", x.reason());
        audit.log("REOPEN", "LotClosing", closing.getId(), "status", LotClosing.CLOSED, LotClosing.REOPENED + ": " + x.reason());
        return get(batchId);
    }

    // ------------------------------------------------------------------ rules

    private List<String> blockers(Batch batch, LotClosing closing) {
        List<String> open = new ArrayList<>();
        if (closing != null && LotClosing.CLOSED.equals(closing.getStatus())) return List.of("the lot is already closed");
        BatchStatus status = batch.getBatchStatus();
        if (status == BatchStatus.RELEASED || status == BatchStatus.REJECTED || status == BatchStatus.HOLD) open.add("batch is " + status);

        List<ProductionRun> all = runs.findByBatchIdOrderByIdAsc(batch.getId());
        if (all.isEmpty()) open.add("no production run");
        all.stream().filter(r -> ProductionRun.IN_PROGRESS.equals(r.getStatus())).forEach(r -> open.add("production run #" + r.getId() + " is still running"));

        Map<Long, String> issued = new LinkedHashMap<>();
        pmc.movements(batch.getId()).stream().filter(m -> m.type() == TransactionType.ISSUE).forEach(m -> issued.put(m.lotId(), m.lotNumber()));
        if (issued.isEmpty()) open.add("no packaging material was issued");
        pmc.reconciliations(batch.getId()).stream().filter(r -> !MaterialReconciliation.RECALCULATION_REQUIRED.equals(r.status())).forEach(r -> issued.remove(r.lotId()));
        issued.values().forEach(lot -> open.add("material lot " + lot + " is not reconciled"));
        return open;
    }

    /** Results that may be right but have to be explained. */
    private static List<String> unusual(LotYield yield, BigDecimal good, ShipperTracking packed) {
        List<String> found = new ArrayList<>();
        if (yield.variance().signum() != 0) found.add(yield.variance().stripTrailingZeros().toPlainString() + " units are unaccounted for");
        if (!yield.withinLimits()) found.add("the yield of " + yield.percent() + " % is outside its limits");
        Long perShipper = unitsPerShipper(packed);
        if (perShipper != null) {
            // The last shipper may be part full, so the shippers may hold up to one shipper more than the good units.
            BigDecimal spare = BigDecimal.valueOf(packed.unitsPacked()).subtract(good);
            if (spare.signum() < 0 || spare.compareTo(BigDecimal.valueOf(perShipper)) >= 0) {
                found.add("the shippers hold " + packed.unitsPacked() + " units but production recorded " + good.stripTrailingZeros().toPlainString() + " good");
            }
        }
        return found;
    }

    private void saveReconciliation(Batch batch, LotClosing c, User user, LocalDateTime now) {
        Reconciliation r = reconciliations.findByBatchId(batch.getId()).orElseGet(Reconciliation::new);
        r.setBatch(batch);
        r.setStartingQuantity(c.getStartingQuantity());
        r.setGoodQuantity(c.getGoodQuantity());
        r.setRejectQuantity(c.getRejectQuantity());
        r.setUnusedQuantity(c.getUnusedQuantity());
        r.setReconciledQuantity(c.getStartingQuantity().subtract(c.getVariance()));
        r.setVariance(c.getVariance());
        r.setStatus(c.getVariance().signum() == 0 ? "RECONCILED" : "INVESTIGATION_REQUIRED");
        r.setCalculatedAt(now);
        r.setCalculatedBy(user.getId());
        r.setRemarks(c.getExplanation());
        reconciliations.save(r);
        audit.log("CALCULATE", "Reconciliation", batch.getId(), "variance", null, c.getVariance());
    }

    private static Long unitsPerShipper(ShipperTracking t) {
        return t.plan() == null ? null : (long) t.plan().unitsPerCarton() * t.plan().cartonsPerShipper();
    }

    private BigDecimal min(Batch b) { return b.getProduct().getYieldMin() == null ? generalMin : b.getProduct().getYieldMin(); }
    private BigDecimal max(Batch b) { return b.getProduct().getYieldMax() == null ? generalMax : b.getProduct().getYieldMax(); }
    private Batch batch(Long id) { return batches.findById(id).orElseThrow(() -> new IllegalArgumentException("Batch not found")); }

    private User currentUser() {
        Long id = CurrentUser.id();
        if (id == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        return users.findById(id).orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    private static BigDecimal sum(List<ProductionEntry> rows, Function<ProductionEntry, BigDecimal> value) {
        return rows.stream().map(value).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
