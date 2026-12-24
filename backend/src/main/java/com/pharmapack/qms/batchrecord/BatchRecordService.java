package com.pharmapack.qms.batchrecord;

import com.pharmapack.qms.aql.*;
import com.pharmapack.qms.audit.*;
import com.pharmapack.qms.auth.CurrentUser;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.batchrecord.BatchRecord.*;
import com.pharmapack.qms.capa.*;
import com.pharmapack.qms.cleaning.*;
import com.pharmapack.qms.clearance.*;
import com.pharmapack.qms.closing.*;
import com.pharmapack.qms.deviation.*;
import com.pharmapack.qms.esignature.*;
import com.pharmapack.qms.handover.*;
import com.pharmapack.qms.ipc.*;
import com.pharmapack.qms.label.*;
import com.pharmapack.qms.pmc.*;
import com.pharmapack.qms.production.*;
import com.pharmapack.qms.qa.*;
import com.pharmapack.qms.reconciliation.*;
import com.pharmapack.qms.serialization.*;
import com.pharmapack.qms.shipper.*;
import com.pharmapack.qms.workforce.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;

import static com.pharmapack.qms.common.Checks.conflict;
import static com.pharmapack.qms.common.Checks.required;

/** Assembles the Digital Batch Record from every module, and releases a batch once its record is complete. */
@Service
public class BatchRecordService {

    private final BatchService batches;
    private final PackagingOrderRepository orders;
    private final PmcService pmc;
    private final CrewAssignmentRepository crew;
    private final LineClearanceService clearances;
    private final ShiftHandoverService handovers;
    private final ShipperService shippers;
    private final LabelService labels;
    private final ProductionRunRepository runs;
    private final ProductionEntryRepository entries;
    private final AqlInspectionRepository aql;
    private final ReconciliationRepository reconciliations;
    private final LotClosingRepository closings;
    private final SerializedUnitRepository units;
    private final SerializationEventRepository events;
    private final VisionResultRepository vision;
    private final DeviationRepository deviations;
    private final CapaRepository capas;
    private final QAReviewRepository reviews;
    private final ElectronicSignatureRepository signatures;
    private final AuditTrailRepository audit;
    private final SignatureService signer;
    private final CleaningService cleaning;
    private final InProcessCheckService inProcess;

    public BatchRecordService(BatchService batches, PackagingOrderRepository orders, PmcService pmc, CrewAssignmentRepository crew,
                              LineClearanceService clearances, ShiftHandoverService handovers, ShipperService shippers, LabelService labels,
                              ProductionRunRepository runs, ProductionEntryRepository entries, AqlInspectionRepository aql,
                              ReconciliationRepository reconciliations, LotClosingRepository closings, SerializedUnitRepository units,
                              SerializationEventRepository events, VisionResultRepository vision, DeviationRepository deviations,
                              CapaRepository capas, QAReviewRepository reviews, ElectronicSignatureRepository signatures,
                              AuditTrailRepository audit, SignatureService signer, CleaningService cleaning, InProcessCheckService inProcess) {
        this.batches = batches;
        this.orders = orders;
        this.pmc = pmc;
        this.crew = crew;
        this.clearances = clearances;
        this.handovers = handovers;
        this.shippers = shippers;
        this.labels = labels;
        this.runs = runs;
        this.entries = entries;
        this.aql = aql;
        this.reconciliations = reconciliations;
        this.closings = closings;
        this.units = units;
        this.events = events;
        this.vision = vision;
        this.deviations = deviations;
        this.capas = capas;
        this.reviews = reviews;
        this.signatures = signatures;
        this.audit = audit;
        this.signer = signer;
        this.cleaning = cleaning;
        this.inProcess = inProcess;
    }

    @Transactional(readOnly = true)
    public BatchRecord get(Long id) {
        BatchResponse batch = batches.get(id);
        var orderRows = orders.findByBatchIdOrderByIdAsc(id).stream().map(PackagingOrderResponse::from).toList();
        var movements = pmc.movements(id);
        var materialRecs = pmc.reconciliations(id);
        var crewRows = crew.findByBatchIdOrderByIdAsc(id).stream().map(CrewAssignmentResponse::from).toList();
        var clearanceRows = clearances.list(id);
        var cleaningRows = cleaning.byIds(clearanceRows.stream().map(LineClearanceResponse::cleaningId).filter(Objects::nonNull).distinct().toList());
        var ipcRows = inProcess.list(id);
        var handoverRows = handovers.list(id);
        ShipperTracking shipperLog = shippers.get(id);
        BatchLabels labelled = labels.get(id);
        Production production = production(id);
        var inspections = aql.findByBatchIdOrderByIdAsc(id).stream().map(AqlInspectionResponse::from).toList();
        var reconciliation = reconciliations.findByBatchId(id).map(ReconciliationResponse::from).orElse(null);
        var closing = closings.findByBatchId(id).map(LotClosingResponse.Closing::from).orElse(null);
        Serialization serialization = serialization(id);
        var deviationRows = deviations.findByBatchIdOrderByIdAsc(id).stream().map(DeviationResponse::from).toList();
        var capaRows = capas.findByDeviationBatchIdOrderByIdAsc(id).stream().map(CapaActionResponse::from).toList();
        var reviewRows = reviews.findByBatchIdOrderByIdAsc(id).stream().map(QAReviewResponse::from).toList();

        // Which records belong to this batch, as (entity name -> ids) used by the audit trail and the signatures.
        Map<String, List<String>> owned = new LinkedHashMap<>();
        owned.put("Batch", List.of(String.valueOf(id)));
        owned.put("PackagingOrder", ids(orderRows, PackagingOrderResponse::id));
        owned.put("CrewAssignment", ids(crewRows, CrewAssignmentResponse::id));
        owned.put("MaterialLot", ids(movements, PmcResponses.Movement::lotId));
        owned.put("MaterialTransaction", ids(movements, PmcResponses.Movement::id));
        owned.put("MaterialReconciliation", ids(materialRecs, PmcResponses.Reconciled::id));
        owned.put("LineCleaning", ids(cleaningRows, CleaningResponse::id));
        owned.put("InProcessCheck", ids(ipcRows, InProcessCheckResponse::id));
        owned.put("LineClearance", ids(clearanceRows, LineClearanceResponse::id));
        owned.put("ProductionRun", ids(production.runs(), ProductionRunResponse::id));
        owned.put("ProductionEntry", ids(production.entries(), ProductionEntryResponse::id));
        owned.put("ShiftHandover", ids(handoverRows, ShiftHandoverResponse::id));
        owned.put("ShipperLog", ids(shipperLog.logs(), ShipperTracking.Log::id));
        owned.put("Pallet", ids(labelled.pallets(), BatchLabels.PalletRow::id));
        owned.put("LabelPrint", ids(labelled.prints(), BatchLabels.Print::id));
        owned.put("LotClosing", closing == null ? List.of() : List.of(String.valueOf(closing.id())));
        owned.put("AqlInspection", ids(inspections, AqlInspectionResponse::id));
        owned.put("Deviation", ids(deviationRows, DeviationResponse::id));
        owned.put("CapaAction", ids(capaRows, CapaActionResponse::id));
        owned.put("QAReview", ids(reviewRows, QAReviewResponse::id));

        // A batch reconciliation is audited under its batch id but signed under its own id.
        Map<String, List<String>> audited = new LinkedHashMap<>(owned);
        audited.put("Reconciliation", List.of(String.valueOf(id)));
        Map<String, List<String>> signed = new LinkedHashMap<>(owned);
        signed.put("Reconciliation", reconciliation == null ? List.of() : List.of(String.valueOf(reconciliation.id())));

        List<AuditTrail> trail = new ArrayList<>();
        audited.forEach((name, keys) -> { if (!keys.isEmpty()) trail.addAll(audit.findByEntityNameAndEntityIdIn(name, keys)); });
        trail.sort(Comparator.comparing(AuditTrail::getId));
        List<ElectronicSignature> signatureRows = new ArrayList<>();
        signed.forEach((name, keys) -> { if (!keys.isEmpty()) signatureRows.addAll(signatures.findByEntityNameAndEntityIdIn(name, keys)); });
        signatureRows.sort(Comparator.comparing(ElectronicSignature::getId));

        Readiness readiness = ReleaseReadiness.evaluate(new ReleaseReadiness.Input(batch.batchStatus(), clearanceRows, production, ipcRows, shipperLog, movements,
                materialRecs, inspections, reconciliation, closing, deviationRows, capaRows, reviewRows, serialization.counts()));

        return new BatchRecord(batch, orderRows, movements, materialRecs, crewRows, cleaningRows, clearanceRows, production, ipcRows, handoverRows, shipperLog, labelled, inspections, reconciliation, closing,
                serialization, deviationRows, capaRows, reviewRows,
                signatureRows.stream().map(ElectronicSignatureResponse::from).toList(), trail, readiness);
    }

    /** QA releases the batch with an e-signature; refused with 409 and the list of blockers while the record is incomplete. */
    @Transactional
    public BatchRecord release(Long id, String reason) {
        CurrentUser.requireAnyRole("QA", "ADMIN");
        required(reason, "reason");
        List<String> blockers = get(id).readiness().checks().stream()
                .filter(c -> c.status() == CheckStatus.FAIL).map(c -> c.label() + " (" + c.detail() + ")").toList();
        if (!blockers.isEmpty()) throw conflict("Batch cannot be released: " + String.join("; ", blockers));
        batches.status(id, BatchStatus.RELEASED);
        signer.sign("Batch", id, "RELEASE", reason);
        return get(id);
    }

    private Production production(Long id) {
        var runRows = runs.findByBatchIdOrderByIdAsc(id).stream().map(ProductionRunResponse::from).toList();
        var entryRows = entries.findByProductionRunBatchIdOrderByIdAsc(id).stream().map(ProductionEntryResponse::from).toList();
        return new Production(runRows, entryRows, sum(entryRows, ProductionEntryResponse::quantityProduced),
                sum(entryRows, ProductionEntryResponse::quantityGood), sum(entryRows, ProductionEntryResponse::quantityReject));
    }

    private Serialization serialization(Long id) {
        var latestEvents = events.findTop50BySerializedUnitBatchIdOrderByIdDesc(id).stream()
                .map(e -> new Event(e.getSerializedUnit().getSerialNumber(), e.getEventType().name(), e.getEventResult(),
                        e.getReasonCode(), e.getOperatorId(), e.getEventTime())).toList();
        var latestVision = vision.findTop50BySerializedUnitBatchIdOrderByIdDesc(id).stream()
                .map(v -> new Vision(v.getSerializedUnit().getSerialNumber(), v.isBarcodePass(), v.isLotPass(), v.isExpiryPass(),
                        v.getDecision().name(), v.getCheckedAt())).toList();
        return new Serialization(units.countByLevelAndStatus(id),
                vision.countBySerializedUnitBatchIdAndDecision(id, VisionDecision.PASS),
                vision.countBySerializedUnitBatchIdAndDecision(id, VisionDecision.FAIL), latestEvents, latestVision);
    }

    private static <T> List<String> ids(List<T> rows, Function<T, Long> id) {
        return rows.stream().map(id).distinct().map(String::valueOf).toList();
    }

    private static <T> BigDecimal sum(List<T> rows, Function<T, BigDecimal> value) {
        return rows.stream().map(value).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
