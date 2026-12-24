package com.pharmapack.qms.batchrecord;

import com.pharmapack.qms.aql.AqlInspectionResponse;
import com.pharmapack.qms.batch.BatchStatus;
import com.pharmapack.qms.batchrecord.BatchRecord.*;
import com.pharmapack.qms.capa.CapaActionResponse;
import com.pharmapack.qms.clearance.*;
import com.pharmapack.qms.closing.LotClosingResponse;
import com.pharmapack.qms.deviation.DeviationResponse;
import com.pharmapack.qms.ipc.InProcessCheckResponse;
import com.pharmapack.qms.pmc.PmcResponses.*;
import com.pharmapack.qms.pmc.TransactionType;
import com.pharmapack.qms.production.*;
import com.pharmapack.qms.qa.QAReviewResponse;
import com.pharmapack.qms.reconciliation.ReconciliationResponse;
import com.pharmapack.qms.serialization.SerialCount;
import com.pharmapack.qms.shipper.ShipperTracking;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Starts from a batch that may be released, then breaks one rule at a time. */
class ReleaseReadinessTest {

    private BatchStatus status = BatchStatus.QA_REVIEW;
    private List<LineClearanceResponse> clearances = List.of(clearance(1L, ClearanceStatus.APPROVED));
    private Production production = output("950", run(1L));
    private List<InProcessCheckResponse> inProcess = List.of(check(1L, "PASS"));
    private ShipperTracking shippers = shippers(true, 40);
    private List<Movement> materials = List.of(issue(1L, "ML-1"));
    private List<Reconciled> materialRecs = List.of(reconciled(1L, "RECONCILED"));
    private List<AqlInspectionResponse> aql = List.of(aql("ACCEPT"));
    private ReconciliationResponse reconciliation = batchReconciliation("RECONCILED");
    private LotClosingResponse.Closing closing = closing("CLOSED", "PASS");
    private List<DeviationResponse> deviations = List.of(deviation("CLOSED"));
    private List<CapaActionResponse> capas = List.of(capa("CLOSED"));
    private List<QAReviewResponse> reviews = List.of(review("FINAL", "PASS"));
    private List<SerialCount> serials = List.of(new SerialCount("UNIT", "AGGREGATED", 10L));

    private Readiness evaluate() {
        return ReleaseReadiness.evaluate(new ReleaseReadiness.Input(status, clearances, production, inProcess, shippers, materials, materialRecs, aql,
                reconciliation, closing, deviations, capas, reviews, serials));
    }

    /** The batch is blocked, and by this check alone. */
    private void assertBlockedOnlyBy(String code) {
        Readiness r = evaluate();
        assertFalse(r.ready());
        assertEquals(List.of(code), r.checks().stream().filter(c -> c.status() == CheckStatus.FAIL).map(Check::code).toList());
    }

    @Test void aCompleteRecordIsReady() { assertTrue(evaluate().ready()); }

    @Test void aBatchOnHoldIsBlocked() { status = BatchStatus.HOLD; assertBlockedOnlyBy("BATCH_STATUS"); }

    @Test void aBatchIsNotReleasedTwice() { status = BatchStatus.RELEASED; assertBlockedOnlyBy("BATCH_STATUS"); }

    @Test void productionOutputIsNeeded() { production = output("0", run(1L)); assertBlockedOnlyBy("PRODUCTION"); }

    @Test void everyLineUsedNeedsAnApprovedClearance() {
        clearances = List.of(clearance(1L, ClearanceStatus.PENDING));
        assertBlockedOnlyBy("LINE_CLEARANCE");
        clearances = List.of(clearance(1L, ClearanceStatus.APPROVED));
        production = output("950", run(1L), run(2L));
        assertBlockedOnlyBy("LINE_CLEARANCE");
        clearances = List.of(clearance(1L, ClearanceStatus.APPROVED), clearance(2L, ClearanceStatus.REJECTED), clearance(2L, ClearanceStatus.APPROVED));
        assertTrue(evaluate().ready());
    }

    @Test void everyRunMustBeFinished() { production = output("950", run(1L), run(1L, "IN_PROGRESS")); assertBlockedOnlyBy("PRODUCTION"); }

    @Test void everyRunIsCheckedAndEndsOnAGoodCheck() {
        inProcess = List.of();
        assertBlockedOnlyBy("IN_PROCESS");
        inProcess = List.of(check(1L, "PASS"), check(1L, "FAIL"));
        assertBlockedOnlyBy("IN_PROCESS");
        inProcess = List.of(check(1L, "FAIL"), check(1L, "PASS"));
        assertTrue(evaluate().ready(), "The deviation of the batch covers the failed check");
        deviations = List.of();
        assertBlockedOnlyBy("IN_PROCESS");
    }

    @Test void aPackingPlanNeedsLoggedShippers() {
        shippers = shippers(true, 0);
        assertBlockedOnlyBy("SHIPPERS");
        shippers = shippers(false, 0);
        assertTrue(evaluate().ready());
    }

    @Test void aBatchWithoutMaterialIsBlocked() { materials = List.of(); assertBlockedOnlyBy("MATERIALS"); }

    @Test void everyIssuedLotMustBeReconciled() {
        materials = List.of(issue(1L, "ML-1"), issue(2L, "ML-2"));
        assertBlockedOnlyBy("MATERIALS");
        materialRecs = List.of(reconciled(1L, "RECONCILED"), reconciled(2L, "RECALCULATION_REQUIRED"));
        assertBlockedOnlyBy("MATERIALS");
    }

    @Test void theLatestAqlResultCounts() {
        aql = List.of(aql("ACCEPT"), aql("REJECT"));
        assertBlockedOnlyBy("AQL");
        aql = List.of(aql("REJECT"), aql("ACCEPT"));
        assertTrue(evaluate().ready());
    }

    @Test void theBatchMustBeReconciled() {
        reconciliation = null;
        assertBlockedOnlyBy("RECONCILIATION");
        reconciliation = batchReconciliation("INVESTIGATION_REQUIRED");
        assertBlockedOnlyBy("RECONCILIATION");
    }

    @Test void anOpenDeviationOrCapaBlocks() {
        deviations = List.of(deviation("OPEN"));
        assertBlockedOnlyBy("QUALITY_EVENTS");
        deviations = List.of(deviation("CLOSED"));
        capas = List.of(capa("OPEN"));
        assertBlockedOnlyBy("QUALITY_EVENTS");
    }

    @Test void unfinishedUnitsBlockButCaseLabelsDoNot() {
        serials = List.of(new SerialCount("UNIT", "COMMISSIONED", 9L), new SerialCount("UNIT", "PRINTED", 1L));
        assertBlockedOnlyBy("SERIALIZATION");
        serials = List.of(new SerialCount("UNIT", "AGGREGATED", 9L), new SerialCount("CASE", "CREATED", 1L));
        assertTrue(evaluate().ready());
    }

    @Test void aBatchWithoutSerialsIsNotBlockedBySerialization() {
        serials = List.of();
        assertTrue(evaluate().ready());
        assertEquals(CheckStatus.NOT_APPLICABLE, evaluate().checks().stream()
                .filter(c -> c.code().equals("SERIALIZATION")).findFirst().orElseThrow().status());
    }

    @Test void theLotMustBeClosed() {
        closing = null;
        assertBlockedOnlyBy("LOT_CLOSING");
        closing = closing("REOPENED", "PASS");
        assertBlockedOnlyBy("LOT_CLOSING");
    }

    @Test void aYieldOutsideItsLimitsNeedsADeviation() {
        closing = closing("CLOSED", "FAIL");
        assertTrue(evaluate().ready());
        deviations = List.of();
        assertBlockedOnlyBy("LOT_CLOSING");
    }

    @Test void theFinalReviewMustFollowTheClosing() {
        reviews = List.of(review("FINAL", "PASS", CLOSED_AT.minusSeconds(1)));
        assertBlockedOnlyBy("QA_REVIEW");
        reviews = List.of(review("FINAL", "PASS", CLOSED_AT));
        assertTrue(evaluate().ready());
    }

    @Test void onlyAFinalQaReviewCounts() { reviews = List.of(review("IPQC", "PASS")); assertBlockedOnlyBy("QA_REVIEW"); }

    // ------------------------------------------------------------------ minimal rows
    private static Production output(String good, ProductionRunResponse... runs) {
        BigDecimal g = new BigDecimal(good);
        return new Production(List.of(runs), List.of(new ProductionEntryResponse(1L, 1L, 1L, "B-1", null, g, g, BigDecimal.ZERO, null, null)), g, g, BigDecimal.ZERO);
    }
    private static ProductionRunResponse run(Long lineId) { return run(lineId, "COMPLETED"); }
    private static ProductionRunResponse run(Long lineId, String status) {
        return new ProductionRunResponse(lineId, 1L, "B-1", "P", "P", lineId, "LINE-" + lineId, "Line", null, null, null, null, null, status, true);
    }
    private static InProcessCheckResponse check(Long runId, String result) {
        return new InProcessCheckResponse(1L, runId, "B-1", "LINE-1", true, true, 144, 144, result, 0, null, "U", null);
    }
    private static LineClearanceResponse clearance(Long lineId, ClearanceStatus status) {
        return new LineClearanceResponse(lineId, 1L, "B-1", lineId, "LINE-" + lineId, status, "u", "U", null, null, null, null, null, List.of());
    }
    private static ShipperTracking shippers(boolean planned, long good) {
        var plan = planned ? new ShipperTracking.Plan(4, 36, 1, BigDecimal.TEN) : null;
        return new ShipperTracking(1L, plan, null, 40, good, 0, 0, 0, List.of(), List.of());
    }
    private static Movement issue(Long lotId, String lot) {
        return new Movement(lotId, lotId, lot, "MAT-001", "Carton", "Demo", 1L, "B-1", TransactionType.ISSUE, BigDecimal.TEN, "EA", 1L, null, null);
    }
    private static Reconciled reconciled(Long lotId, String status) {
        return new Reconciled(lotId, 1L, "B-1", lotId, "ML", "MAT-001", BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO, status, null, null);
    }
    private static AqlInspectionResponse aql(String result) {
        return new AqlInspectionResponse(1L, 1L, "B-1", "P", "P", 1L, "AQL", null, null, 125, 0, result, null);
    }
    private static ReconciliationResponse batchReconciliation(String status) {
        return new ReconciliationResponse(1L, 1L, "B-1", "P", "P", null, null, null, null, null, null, status, null, null, null);
    }
    private static DeviationResponse deviation(String status) {
        return new DeviationResponse(1L, "DEV-1", 1L, "B-1", "P", "P", "t", "d", "MINOR", status, null, null, null);
    }
    private static CapaActionResponse capa(String status) {
        return new CapaActionResponse(1L, 1L, "DEV-1", 1L, "B-1", "P", "P", "CORRECTIVE", "a", null, null, null, status, null);
    }
    private static final LocalDateTime CLOSED_AT = LocalDateTime.of(2026, 12, 1, 15, 0);
    private static LotClosingResponse.Closing closing(String status, String yield) {
        return new LotClosingResponse.Closing(1L, null, null, null, null, null, BigDecimal.TEN, null, null, yield, null, null, status, "U", CLOSED_AT);
    }
    private static QAReviewResponse review(String type, String decision) { return review(type, decision, CLOSED_AT.plusHours(1)); }
    private static QAReviewResponse review(String type, String decision, LocalDateTime at) {
        return new QAReviewResponse(1L, 1L, "B-1", "P", "P", null, type, decision, at, null);
    }
}
