package com.pharmapack.qms.pmc;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.CurrentUser;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.esignature.SignatureService;
import com.pharmapack.qms.master.*;
import com.pharmapack.qms.supplier.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static com.pharmapack.qms.common.Checks.*;

/**
 * Packaging Material Control: receive into QUARANTINE, inspect, QA release or reject, issue to a batch,
 * return what was not used, then reconcile every lot (issued = returned + used + rejected).
 */
@Service
public class PmcService {

    /** A batch in one of these states takes no more material movements. */
    private static final Set<BatchStatus> CLOSED_BATCH = EnumSet.of(BatchStatus.RELEASED, BatchStatus.REJECTED, BatchStatus.HOLD);

    private final MaterialLotRepository lots;
    private final MaterialInspectionRepository inspections;
    private final MaterialTransactionRepository transactions;
    private final MaterialReconciliationRepository reconciliations;
    private final MaterialRepository materials;
    private final SupplierRepository suppliers;
    private final BatchRepository batches;
    private final AuditTrailService audit;
    private final SignatureService signatures;

    public PmcService(MaterialLotRepository lots, MaterialInspectionRepository inspections,
                      MaterialTransactionRepository transactions, MaterialReconciliationRepository reconciliations,
                      MaterialRepository materials, SupplierRepository suppliers, BatchRepository batches,
                      AuditTrailService audit, SignatureService signatures) {
        this.lots = lots;
        this.inspections = inspections;
        this.transactions = transactions;
        this.reconciliations = reconciliations;
        this.materials = materials;
        this.suppliers = suppliers;
        this.batches = batches;
        this.audit = audit;
        this.signatures = signatures;
    }

    public record Receive(Long materialId, Long supplierId, String lotNumber, BigDecimal quantity, LocalDate expiryDate, String remarks) {}
    public record Inspect(Integer sampleSize, Integer defectsFound, Boolean coaVerified, String result, String remarks) {}
    public enum Decision { RELEASE, REJECT }
    public record Disposition(Decision decision, String reason) {}
    public record Move(Long batchId, BigDecimal quantity, String remarks) {}
    public record Reconcile(Long batchId, BigDecimal usedQuantity, BigDecimal rejectedQuantity, String remarks) {}

    @Transactional(readOnly = true)
    public List<PmcResponses.Lot> lots() {
        return lots.findAllByOrderByIdDesc().stream().map(PmcResponses.Lot::from).toList();
    }

    @Transactional(readOnly = true)
    public List<PmcResponses.Inspection> inspections(Long lotId) {
        return inspections.findByMaterialLotIdOrderByIdDesc(lotId).stream().map(PmcResponses.Inspection::from).toList();
    }

    /** Movements of one batch, or the latest 200 overall. */
    @Transactional(readOnly = true)
    public List<PmcResponses.Movement> movements(Long batchId) {
        var rows = batchId == null ? transactions.findTop200ByOrderByIdDesc() : transactions.findByBatchIdOrderByIdAsc(batchId);
        return rows.stream().map(PmcResponses.Movement::from).toList();
    }

    @Transactional(readOnly = true)
    public List<PmcResponses.Reconciled> reconciliations(Long batchId) {
        return reconciliations.findByBatchIdOrderByIdAsc(batchId).stream().map(PmcResponses.Reconciled::from).toList();
    }

    @Transactional
    public PmcResponses.Lot receive(Receive x) {
        required(x.materialId(), "materialId");
        required(x.supplierId(), "supplierId");
        required(x.lotNumber(), "lotNumber");
        positive(x.quantity(), "quantity");
        Material material = materials.findById(x.materialId()).orElseThrow(() -> new IllegalArgumentException("Material not found"));
        Supplier supplier = suppliers.findById(x.supplierId()).orElseThrow(() -> new IllegalArgumentException("Supplier not found"));
        if (supplier.getQualificationStatus() == SupplierQualification.SUSPENDED) {
            throw conflict("Supplier " + supplier.getSupplierCode() + " is SUSPENDED; its material cannot be received");
        }
        if (expired(x.expiryDate())) throw new IllegalArgumentException("Material lot is already expired");
        if (lots.existsByMaterialIdAndLotNumber(material.getId(), x.lotNumber())) {
            throw new IllegalArgumentException("Duplicate lot number for this material");
        }
        MaterialLot lot = lots.save(MaterialLot.builder().material(material).supplier(supplier)
                .supplierName(supplier.getSupplierName()).lotNumber(x.lotNumber()).quantity(x.quantity())
                .receivedQuantity(x.quantity()).expiryDate(x.expiryDate()).status(LotStatus.QUARANTINE)
                .receivedAt(LocalDateTime.now()).receivedBy(CurrentUser.id()).build());
        saveMovement(lot, null, TransactionType.RECEIPT, x.quantity(), x.remarks());
        audit.log("RECEIVE", "MaterialLot", lot.getId(), "status", null, LotStatus.QUARANTINE);
        return PmcResponses.Lot.from(lot);
    }

    @Transactional
    public PmcResponses.Inspection inspect(Long lotId, Inspect x) {
        MaterialLot lot = lock(lotId);
        if (lot.getStatus() != LotStatus.QUARANTINE) {
            throw conflict("Only a lot in QUARANTINE can be inspected; this lot is " + lot.getStatus());
        }
        if (x.sampleSize() == null || x.sampleSize() < 1) throw new IllegalArgumentException("sampleSize must be at least 1");
        int defects = x.defectsFound() == null ? 0 : x.defectsFound();
        if (defects < 0 || defects > x.sampleSize()) throw new IllegalArgumentException("defectsFound must be between 0 and sampleSize");
        if (!"PASS".equals(x.result()) && !"FAIL".equals(x.result())) throw new IllegalArgumentException("result must be PASS or FAIL");
        boolean coa = Boolean.TRUE.equals(x.coaVerified());
        if ("PASS".equals(x.result()) && !coa) throw new IllegalArgumentException("A PASS needs a verified certificate (coaVerified)");

        MaterialInspection saved = inspections.save(MaterialInspection.builder().materialLot(lot).inspectedBy(CurrentUser.id())
                .inspectedAt(LocalDateTime.now()).sampleSize(x.sampleSize()).defectsFound(defects).coaVerified(coa)
                .result(x.result()).remarks(x.remarks()).build());
        audit.log("INSPECT", "MaterialLot", lotId, "inspectionResult", null, x.result());
        return PmcResponses.Inspection.from(saved);
    }

    /** QA decision on a quarantined lot, e-signed by the caller. */
    @Transactional
    public PmcResponses.Lot dispose(Long lotId, Disposition x) {
        CurrentUser.requireAnyRole("QA", "ADMIN");
        required(x.decision(), "decision");
        required(x.reason(), "reason");
        MaterialLot lot = lock(lotId);
        if (lot.getStatus() != LotStatus.QUARANTINE) throw conflict("This lot is already " + lot.getStatus());
        if (x.decision() == Decision.RELEASE) {
            boolean passed = inspections.findFirstByMaterialLotIdOrderByIdDesc(lotId)
                    .map(i -> "PASS".equals(i.getResult())).orElse(false);
            if (!passed) throw conflict("A lot can be released only after its latest inspection is PASS");
            if (expired(lot.getExpiryDate())) throw conflict("An expired lot cannot be released");
        }
        LotStatus status = x.decision() == Decision.RELEASE ? LotStatus.RELEASED : LotStatus.REJECTED;
        lot.setStatus(status);
        lots.save(lot);
        signatures.sign("MaterialLot", lotId, x.decision().name(), x.reason());
        audit.log("STATUS_CHANGE", "MaterialLot", lotId, "status", LotStatus.QUARANTINE, status);
        return PmcResponses.Lot.from(lot);
    }

    @Transactional
    public PmcResponses.Movement issue(Long lotId, Move x) {
        positive(x.quantity(), "quantity");
        Batch batch = openBatch(x.batchId());
        MaterialLot lot = lock(lotId);
        if (lot.getStatus() != LotStatus.RELEASED) {
            throw conflict("Only a RELEASED lot can be issued; lot " + lot.getLotNumber() + " is " + lot.getStatus());
        }
        if (expired(lot.getExpiryDate())) throw conflict("Lot " + lot.getLotNumber() + " expired on " + lot.getExpiryDate());
        if (x.quantity().compareTo(lot.getQuantity()) > 0) {
            throw conflict("Cannot issue " + plain(x.quantity()) + ": only " + plain(lot.getQuantity()) + " available");
        }
        lot.setQuantity(lot.getQuantity().subtract(x.quantity()));
        return move(lot, batch, TransactionType.ISSUE, x);
    }

    @Transactional
    public PmcResponses.Movement giveBack(Long lotId, Move x) {
        positive(x.quantity(), "quantity");
        Batch batch = openBatch(x.batchId());
        MaterialLot lot = lock(lotId);
        BigDecimal outstanding = transactions.total(lotId, batch.getId(), TransactionType.ISSUE)
                .subtract(transactions.total(lotId, batch.getId(), TransactionType.RETURN));
        if (x.quantity().compareTo(outstanding) > 0) {
            throw conflict("Cannot return " + plain(x.quantity()) + ": only " + plain(outstanding) + " is still out with this batch");
        }
        lot.setQuantity(lot.getQuantity().add(x.quantity()));
        return move(lot, batch, TransactionType.RETURN, x);
    }

    @Transactional
    public PmcResponses.Reconciled reconcile(Long lotId, Reconcile x) {
        BigDecimal used = notNegative(x.usedQuantity(), "usedQuantity");
        BigDecimal rejected = notNegative(x.rejectedQuantity(), "rejectedQuantity");
        Batch batch = openBatch(x.batchId());
        MaterialLot lot = lock(lotId);
        BigDecimal issued = transactions.total(lotId, batch.getId(), TransactionType.ISSUE);
        if (issued.signum() == 0) throw conflict("This lot was never issued to batch " + batch.getBatchNumber());
        BigDecimal returned = transactions.total(lotId, batch.getId(), TransactionType.RETURN);
        BigDecimal variance = issued.subtract(returned).subtract(used).subtract(rejected);

        MaterialReconciliation r = reconciliations.findByBatchIdAndMaterialLotId(batch.getId(), lotId).orElseGet(MaterialReconciliation::new);
        BigDecimal old = r.getVariance();
        r.setBatch(batch);
        r.setMaterialLot(lot);
        r.setIssuedQuantity(issued);
        r.setReturnedQuantity(returned);
        r.setUsedQuantity(used);
        r.setRejectedQuantity(rejected);
        r.setVariance(variance);
        r.setStatus(variance.signum() == 0 ? MaterialReconciliation.RECONCILED : MaterialReconciliation.INVESTIGATION_REQUIRED);
        r.setCalculatedBy(CurrentUser.id());
        r.setCalculatedAt(LocalDateTime.now());
        r.setRemarks(x.remarks());
        MaterialReconciliation saved = reconciliations.save(r);
        audit.log("CALCULATE", "MaterialReconciliation", saved.getId(), "variance", old, variance);
        return PmcResponses.Reconciled.from(saved);
    }

    // ------------------------------------------------------------------ helpers

    private PmcResponses.Movement move(MaterialLot lot, Batch batch, TransactionType type, Move x) {
        lots.save(lot);
        MaterialTransaction t = saveMovement(lot, batch, type, x.quantity(), x.remarks());
        reconciliations.findByBatchIdAndMaterialLotId(batch.getId(), lot.getId()).ifPresent(r -> {
            r.setStatus(MaterialReconciliation.RECALCULATION_REQUIRED);
            reconciliations.save(r);
        });
        audit.log(type.name(), "MaterialTransaction", t.getId(), "quantity", null, plain(x.quantity()));
        return PmcResponses.Movement.from(t);
    }

    private MaterialTransaction saveMovement(MaterialLot lot, Batch batch, TransactionType type, BigDecimal quantity, String remarks) {
        return transactions.save(MaterialTransaction.builder().materialLot(lot).batch(batch).transactionType(type)
                .quantity(quantity).performedBy(CurrentUser.id()).performedAt(LocalDateTime.now()).remarks(remarks).build());
    }

    private MaterialLot lock(Long lotId) {
        return lots.findForUpdate(lotId).orElseThrow(() -> new IllegalArgumentException("Material lot not found: " + lotId));
    }

    private Batch openBatch(Long batchId) {
        required(batchId, "batchId");
        Batch b = batches.findById(batchId).orElseThrow(() -> new IllegalArgumentException("Batch not found"));
        if (CLOSED_BATCH.contains(b.getBatchStatus())) {
            throw conflict("Batch " + b.getBatchNumber() + " is " + b.getBatchStatus() + "; its material can no longer change");
        }
        return b;
    }

    private static boolean expired(LocalDate date) { return date != null && date.isBefore(LocalDate.now()); }

    private static String plain(BigDecimal v) { return v.signum() == 0 ? "0" : v.stripTrailingZeros().toPlainString(); }
}
