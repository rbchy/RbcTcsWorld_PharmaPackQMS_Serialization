package com.pharmapack.qms.batchrecord;

import com.pharmapack.qms.aql.AqlInspectionResponse;
import com.pharmapack.qms.audit.AuditTrail;
import com.pharmapack.qms.batch.BatchResponse;
import com.pharmapack.qms.capa.CapaActionResponse;
import com.pharmapack.qms.cleaning.CleaningResponse;
import com.pharmapack.qms.clearance.LineClearanceResponse;
import com.pharmapack.qms.closing.LotClosingResponse;
import com.pharmapack.qms.deviation.DeviationResponse;
import com.pharmapack.qms.esignature.ElectronicSignatureResponse;
import com.pharmapack.qms.handover.ShiftHandoverResponse;
import com.pharmapack.qms.ipc.InProcessCheckResponse;
import com.pharmapack.qms.label.BatchLabels;
import com.pharmapack.qms.pmc.PmcResponses;
import com.pharmapack.qms.production.*;
import com.pharmapack.qms.qa.QAReviewResponse;
import com.pharmapack.qms.reconciliation.ReconciliationResponse;
import com.pharmapack.qms.serialization.SerialCount;
import com.pharmapack.qms.shipper.ShipperTracking;
import com.pharmapack.qms.workforce.CrewAssignmentResponse;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Everything recorded against one batch, from the packaging order to the release signature. */
public record BatchRecord(
        BatchResponse batch,
        List<PackagingOrderResponse> orders,
        List<PmcResponses.Movement> materials,
        List<PmcResponses.Reconciled> materialReconciliations,
        List<CrewAssignmentResponse> crew,
        /* those the line clearances rest on */
        List<CleaningResponse> cleanings,
        List<LineClearanceResponse> lineClearances,
        Production production,
        List<InProcessCheckResponse> inProcessChecks,
        List<ShiftHandoverResponse> handovers,
        ShipperTracking shippers,
        BatchLabels labels,
        List<AqlInspectionResponse> aqlInspections,
        /* null until it has been calculated */
        ReconciliationResponse reconciliation,
        /* null until the lot has been closed once */
        LotClosingResponse.Closing lotClosing,
        Serialization serialization,
        List<DeviationResponse> deviations,
        List<CapaActionResponse> capaActions,
        List<QAReviewResponse> qaReviews,
        List<ElectronicSignatureResponse> signatures,
        List<AuditTrail> auditTrail,
        Readiness readiness) {

    public record Production(List<ProductionRunResponse> runs, List<ProductionEntryResponse> entries,
                             BigDecimal produced, BigDecimal good, BigDecimal reject) {}

    /** Counts cover every serial; the event and vision lists are the latest 50. */
    public record Serialization(List<SerialCount> counts, long visionPass, long visionFail,
                                List<Event> latestEvents, List<Vision> latestVision) {}

    public record Event(String serialNumber, String eventType, String result, String reasonCode, Long operatorId, LocalDateTime at) {}

    public record Vision(String serialNumber, boolean barcodePass, boolean lotPass, boolean expiryPass, String decision, LocalDateTime at) {}

    public enum CheckStatus { PASS, FAIL, NOT_APPLICABLE }

    public record Check(String code, String label, CheckStatus status, String detail) {}

    public record Readiness(boolean ready, List<Check> checks) {}
}
