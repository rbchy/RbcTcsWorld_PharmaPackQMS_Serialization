package com.pharmapack.qms.closing;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.closing.LotClosingService.*;
import com.pharmapack.qms.esignature.SignatureService;
import com.pharmapack.qms.pmc.*;
import com.pharmapack.qms.product.Product;
import com.pharmapack.qms.production.*;
import com.pharmapack.qms.reconciliation.*;
import com.pharmapack.qms.shipper.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LotClosingServiceTest {

    private static final BigDecimal MIN = new BigDecimal("95"), MAX = new BigDecimal("100");

    private final LotClosingRepository closings = mock(LotClosingRepository.class);
    private final BatchRepository batches = mock(BatchRepository.class);
    private final BatchService batchService = mock(BatchService.class);
    private final ProductionRunRepository runs = mock(ProductionRunRepository.class);
    private final ProductionEntryRepository entries = mock(ProductionEntryRepository.class);
    private final PmcService pmc = mock(PmcService.class);
    private final ShipperService shippers = mock(ShipperService.class);
    private final ReconciliationRepository reconciliations = mock(ReconciliationRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final SignatureService signatures = mock(SignatureService.class);
    private final LotClosingService service = new LotClosingService(closings, batches, batchService, runs, entries, pmc, shippers,
            reconciliations, users, signatures, mock(AuditTrailService.class), MIN, MAX);

    private final User lead = User.builder().id(1L).username("lead").fullName("Lead").build();
    private final Product product = Product.builder().id(1L).productCode("P-1").build();
    private final Batch batch = Batch.builder().product(product).id(7L).batchNumber("B-7").lotSize(dec("1000")).build();
    private final ProductionRun run = ProductionRun.builder().id(9L).batch(batch).status("COMPLETED").build();
    private LotClosing stored;
    private Reconciliation reconciliation;

    @BeforeEach
    void setUp() {
        TestLogin.as(lead, "SUPERVISOR");
        when(users.findById(1L)).thenReturn(Optional.of(lead));
        when(batches.findById(7L)).thenReturn(Optional.of(batch));
        when(runs.findByBatchIdOrderByIdAsc(7L)).thenReturn(List.of(run));
        when(pmc.movements(7L)).thenReturn(List.of(new PmcResponses.Movement(1L, 5L, "ML-5", "M", "Carton", "S", 7L, "B-7", TransactionType.ISSUE, BigDecimal.TEN, "EA", 1L, null, null)));
        materialStatus("RECONCILED");
        produced("970", "20");
        packed(null);
        when(closings.findByBatchId(7L)).thenAnswer(i -> Optional.ofNullable(stored));
        when(closings.save(any())).thenAnswer(i -> { stored = i.getArgument(0); stored.setId(3L); return stored; });
        when(reconciliations.findByBatchId(7L)).thenAnswer(i -> Optional.ofNullable(reconciliation));
        when(reconciliations.save(any())).thenAnswer(i -> reconciliation = i.getArgument(0));
    }

    @AfterEach
    void tearDown() { TestLogin.clear(); }

    private static BigDecimal dec(String v) { return new BigDecimal(v); }

    private void materialStatus(String status) {
        when(pmc.reconciliations(7L)).thenReturn(List.of(new PmcResponses.Reconciled(1L, 7L, "B-7", 5L, "ML-5", "M", null, null, null, null, null, status, null, null)));
    }

    private void produced(String good, String reject) {
        ProductionEntry e = new ProductionEntry();
        e.setQuantityGood(dec(good));
        e.setQuantityReject(dec(reject));
        when(entries.findByProductionRunBatchIdOrderByIdAsc(7L)).thenReturn(List.of(e));
    }

    /** 10 units per carton, 10 cartons per shipper; null = no packing plan. */
    private void packed(Long goodShippers) {
        var plan = goodShippers == null ? null : new ShipperTracking.Plan(10, 10, 1, BigDecimal.ONE);
        long units = goodShippers == null ? 0 : goodShippers * 100;
        when(shippers.get(7L)).thenReturn(new ShipperTracking(7L, plan, null, 10, 0, 0, units / 10, units, List.of(), List.of()));
    }

    private LotClosingResponse close(String starting, String unused, String explanation) {
        return service.close(7L, new Close(dec(starting), dec(unused), explanation));
    }

    private static void assertRefused(int code, Executable call) {
        assertEquals(code, assertThrows(ResponseStatusException.class, call).getStatusCode().value());
    }

    // ------------------------------------------------------------------ arithmetic
    @ParameterizedTest(name = "{0} started, {1} unused, {2} good, {3} reject: {4} %, variance {5}, within limits {6}")
    @CsvSource({
            "1000, 10,  970,   20, 97.98,   0, true",
            "1000,  0,  950,   50, 95.00,   0, true",
            "1000,  0, 1000,    0, 100.00,  0, true",
            "1000,  0, 1001,    0, 100.10, -1, false",
            "1000,  0,  949,   50, 94.90,   1, false",
            "100000, 0, 94996, 5004, 95.00, 0, false"})
    void yieldAndVariance(String starting, String unused, String good, String reject, String percent, String variance, boolean within) {
        LotYield y = LotYield.of(dec(starting), dec(unused), dec(good), dec(reject), MIN, MAX);
        assertEquals(dec(percent), y.percent());
        assertEquals(0, dec(variance).compareTo(y.variance()));
        assertEquals(within, y.withinLimits());
    }

    @Test
    void nothingUsedHasNoYield() {
        assertThrows(IllegalArgumentException.class, () -> close("1000", "1000", null));
    }

    // ------------------------------------------------------------------ closing
    @Test
    void closingReconcilesTheBatchAndEndsPackaging() {
        var c = close("1000", "10", null).closing();
        assertEquals("PASS", c.yieldResult());
        assertEquals("RECONCILED", reconciliation.getStatus());
        assertEquals(0, dec("970").compareTo(reconciliation.getGoodQuantity()));
        verify(batchService).status(7L, BatchStatus.PACKAGING_COMPLETED);
        verify(signatures).sign("LotClosing", 3L, "CLOSE", "Yield 97.98 %, PASS");
        assertRefused(409, () -> close("1000", "10", null));
    }

    @Test
    void missingUnitsNeedAnExplanationAndAnInvestigation() {
        assertThrows(IllegalArgumentException.class, () -> close("1000", "5", " "));
        assertNull(stored);
        assertEquals("PASS", close("1000", "5", "Five units lost at start-up").closing().yieldResult());
        assertEquals("INVESTIGATION_REQUIRED", reconciliation.getStatus());
    }

    @Test
    void aYieldOutsideTheLimitsNeedsAnExplanation() {
        produced("900", "100");
        assertThrows(IllegalArgumentException.class, () -> close("1000", "0", null));
        assertEquals("FAIL", close("1000", "0", "Blister sealing fault").closing().yieldResult());
    }

    @Test
    void theLimitsOfTheProductComeFirst() {
        product.setYieldMin(dec("98.5"));
        product.setYieldMax(dec("101"));
        assertEquals(dec("98.5"), service.get(7L).yieldMin());
        assertThrows(IllegalArgumentException.class, () -> close("1000", "10", null)); // 97.98 % passes the general limits
        var c = close("1000", "10", "Slow start").closing();
        assertEquals("FAIL", c.yieldResult());
        product.setYieldMin(dec("90"));
        assertEquals(dec("98.5"), service.get(7L).closing().yieldMin());
    }

    @Test
    void theShippersMustHoldTheGoodUnits() {
        packed(10L); // 1000 units of space for 970 good units: the last shipper is part full
        assertDoesNotThrow(() -> close("1000", "10", null));
        stored = null;
        packed(9L);
        assertThrows(IllegalArgumentException.class, () -> close("1000", "10", null));
        packed(11L);
        assertThrows(IllegalArgumentException.class, () -> close("1000", "10", null));
    }

    @Test
    void openWorkBlocksClosing() {
        run.setStatus("IN_PROGRESS");
        assertRefused(409, () -> close("1000", "10", null));
        run.setStatus("COMPLETED");
        materialStatus("RECALCULATION_REQUIRED");
        assertRefused(409, () -> close("1000", "10", null));
        assertEquals(List.of("material lot ML-5 is not reconciled"), service.get(7L).blockers());
        assertNull(stored);
    }

    @Test
    void anOperatorCannotClose() {
        TestLogin.as(lead, "OPERATOR");
        assertRefused(403, () -> close("1000", "10", null));
    }

    // ------------------------------------------------------------------ reopening
    @Test
    void qaReopensAndTheLotIsClosedAgain() {
        close("1000", "10", null);
        assertRefused(403, () -> service.reopen(7L, new Reopen("Wrong count")));
        TestLogin.as(lead, "QA");
        assertEquals("REOPENED", service.reopen(7L, new Reopen("Wrong count")).closing().status());
        assertEquals("RECALCULATION_REQUIRED", reconciliation.getStatus());
        verify(batchService).status(7L, BatchStatus.PACKAGING_IN_PROGRESS);
        assertRefused(409, () -> service.reopen(7L, new Reopen("twice")));
        assertEquals("CLOSED", close("1000", "10", null).closing().status());
    }

    @Test
    void aReleasedLotStaysClosed() {
        close("1000", "10", null);
        TestLogin.as(lead, "QA");
        batch.setBatchStatus(BatchStatus.RELEASED);
        assertRefused(409, () -> service.reopen(7L, new Reopen("Too late")));
    }
}
