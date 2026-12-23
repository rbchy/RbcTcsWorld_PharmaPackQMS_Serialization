package com.pharmapack.qms.pmc;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.TestLogin;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.esignature.SignatureService;
import com.pharmapack.qms.master.*;
import com.pharmapack.qms.pmc.PmcService.*;
import com.pharmapack.qms.supplier.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Packaging material control: quarantine -> inspection -> QA release -> issue -> return -> reconciliation. */
class PmcServiceTest {

    private static final long LOT = 5L, BATCH = 7L;

    private final MaterialLotRepository lots = mock(MaterialLotRepository.class);
    private final MaterialInspectionRepository inspections = mock(MaterialInspectionRepository.class);
    private final MaterialTransactionRepository transactions = mock(MaterialTransactionRepository.class);
    private final MaterialReconciliationRepository reconciliations = mock(MaterialReconciliationRepository.class);
    private final MaterialRepository materials = mock(MaterialRepository.class);
    private final SupplierRepository suppliers = mock(SupplierRepository.class);
    private final BatchRepository batches = mock(BatchRepository.class);
    private final SignatureService signatures = mock(SignatureService.class);
    private final PmcService pmc = new PmcService(lots, inspections, transactions, reconciliations, materials, suppliers,
            batches, mock(AuditTrailService.class), signatures);

    private final Map<TransactionType, BigDecimal> totals = new EnumMap<>(TransactionType.class);
    private final Material carton = new Material();
    private final Supplier supplier = Supplier.builder().id(1L).supplierCode("SUP-001").supplierName("Demo").build();
    private MaterialLot lot;
    private Batch batch;
    private MaterialReconciliation stored;

    @BeforeEach
    void setUp() {
        TestLogin.as("QA");
        carton.setId(1L);
        carton.setMaterialCode("MAT-001");
        carton.setMaterialName("Printed Carton");
        carton.setUom("EA");
        lot = MaterialLot.builder().id(LOT).material(carton).supplier(supplier).supplierName("Demo").lotNumber("ML-9")
                .quantity(dec("100")).receivedQuantity(dec("100")).expiryDate(LocalDate.now().plusYears(1))
                .status(LotStatus.RELEASED).build();
        batch = Batch.builder().id(BATCH).batchNumber("B-7").lotSize(dec("1000")).build();

        when(lots.findForUpdate(LOT)).thenAnswer(i -> Optional.of(lot));
        when(lots.save(any())).thenAnswer(i -> i.getArgument(0));
        when(batches.findById(BATCH)).thenReturn(Optional.of(batch));
        when(materials.findById(1L)).thenReturn(Optional.of(carton));
        when(suppliers.findById(1L)).thenReturn(Optional.of(supplier));
        when(inspections.save(any())).thenAnswer(i -> i.getArgument(0));
        when(transactions.total(eq(LOT), eq(BATCH), any())).thenAnswer(i -> totals.getOrDefault(i.<TransactionType>getArgument(2), BigDecimal.ZERO));
        when(transactions.save(any())).thenAnswer(i -> {
            MaterialTransaction t = i.getArgument(0);
            totals.merge(t.getTransactionType(), t.getQuantity(), BigDecimal::add);
            return t;
        });
        when(reconciliations.findByBatchIdAndMaterialLotId(BATCH, LOT)).thenAnswer(i -> Optional.ofNullable(stored));
        when(reconciliations.save(any())).thenAnswer(i -> stored = i.getArgument(0));
    }

    @AfterEach
    void tearDown() { TestLogin.clear(); }

    private static BigDecimal dec(String v) { return new BigDecimal(v); }

    private static void assertNumber(String expected, BigDecimal actual) { assertEquals(0, dec(expected).compareTo(actual), "was " + actual); }

    private static void assertStatus(int code, org.junit.jupiter.api.function.Executable call) {
        assertEquals(code, assertThrows(ResponseStatusException.class, call).getStatusCode().value());
    }

    private Move move(String quantity) { return new Move(BATCH, dec(quantity), null); }

    private Receive delivery(LocalDate expiry) { return new Receive(1L, 1L, "ML-NEW", dec("500"), expiry, null); }

    // ------------------------------------------------------------------ receiving
    @Test
    void aReceivedLotStartsInQuarantine() {
        var r = pmc.receive(delivery(LocalDate.now().plusYears(1)));
        assertEquals(LotStatus.QUARANTINE, r.status());
        assertNumber("500", r.availableQuantity());
        assertNumber("500", totals.get(TransactionType.RECEIPT));
    }

    @Test
    void materialFromASuspendedSupplierIsRefused() {
        supplier.setQualificationStatus(SupplierQualification.SUSPENDED);
        assertStatus(409, () -> pmc.receive(delivery(null)));
        verify(lots, never()).save(any());
    }

    @Test
    void anExpiredDeliveryIsRefusedButOneExpiringTodayIsNot() {
        assertThrows(IllegalArgumentException.class, () -> pmc.receive(delivery(LocalDate.now().minusDays(1))));
        assertDoesNotThrow(() -> pmc.receive(delivery(LocalDate.now())));
    }

    // ------------------------------------------------------------------ inspection and disposition
    @Test
    void aPassNeedsAVerifiedCertificate() {
        lot.setStatus(LotStatus.QUARANTINE);
        assertThrows(IllegalArgumentException.class, () -> pmc.inspect(LOT, new Inspect(20, 0, false, "PASS", null)));
        assertEquals("PASS", pmc.inspect(LOT, new Inspect(20, 0, true, "PASS", null)).result());
    }

    @Test
    void releaseNeedsAPassingLatestInspection() {
        lot.setStatus(LotStatus.QUARANTINE);
        var release = new Disposition(Decision.RELEASE, "Meets specification");
        assertStatus(409, () -> pmc.dispose(LOT, release));

        when(inspections.findFirstByMaterialLotIdOrderByIdDesc(LOT)).thenReturn(Optional.of(MaterialInspection.builder().result("FAIL").build()));
        assertStatus(409, () -> pmc.dispose(LOT, release));

        when(inspections.findFirstByMaterialLotIdOrderByIdDesc(LOT)).thenReturn(Optional.of(MaterialInspection.builder().result("PASS").build()));
        assertEquals(LotStatus.RELEASED, pmc.dispose(LOT, release).status());
        verify(signatures).sign("MaterialLot", LOT, "RELEASE", "Meets specification");
    }

    @Test
    void onlyQaCanDecideOnALot() {
        lot.setStatus(LotStatus.QUARANTINE);
        TestLogin.as("OPERATOR");
        assertStatus(403, () -> pmc.dispose(LOT, new Disposition(Decision.REJECT, "Damaged")));
        assertEquals(LotStatus.QUARANTINE, lot.getStatus());
        verifyNoInteractions(signatures);
    }

    // ------------------------------------------------------------------ issue and return
    @ParameterizedTest
    @EnumSource(value = LotStatus.class, names = "RELEASED", mode = EnumSource.Mode.EXCLUDE)
    void onlyAReleasedLotCanBeIssued(LotStatus status) {
        lot.setStatus(status);
        assertStatus(409, () -> pmc.issue(LOT, move("1")));
        assertNumber("100", lot.getQuantity());
    }

    @Test
    void anExpiredLotCannotBeIssued() {
        lot.setExpiryDate(LocalDate.now().minusDays(1));
        assertStatus(409, () -> pmc.issue(LOT, move("1")));
    }

    @Test
    void theWholeBalanceCanBeIssuedButNotMore() {
        assertStatus(409, () -> pmc.issue(LOT, move("100.001")));
        pmc.issue(LOT, move("100"));
        assertNumber("0", lot.getQuantity());
    }

    @ParameterizedTest
    @EnumSource(value = BatchStatus.class, names = {"RELEASED", "REJECTED", "HOLD"})
    void aClosedBatchTakesNoMoreMaterial(BatchStatus status) {
        batch.setBatchStatus(status);
        assertStatus(409, () -> pmc.issue(LOT, move("1")));
    }

    @Test
    void onlyWhatIsStillOutCanBeReturned() {
        pmc.issue(LOT, move("60"));
        pmc.giveBack(LOT, move("10"));
        assertNumber("50", lot.getQuantity());
        assertStatus(409, () -> pmc.giveBack(LOT, move("50.001")));
        pmc.giveBack(LOT, move("50"));
        assertNumber("100", lot.getQuantity());
    }

    // ------------------------------------------------------------------ reconciliation
    @Test
    void issuedMustEqualReturnedPlusUsedPlusRejected() {
        pmc.issue(LOT, move("60"));
        pmc.giveBack(LOT, move("10"));

        var balanced = pmc.reconcile(LOT, new Reconcile(BATCH, dec("48"), dec("2"), null));
        assertEquals("RECONCILED", balanced.status());

        var lost = pmc.reconcile(LOT, new Reconcile(BATCH, dec("47"), dec("2"), null));
        assertEquals("INVESTIGATION_REQUIRED", lost.status());
        assertNumber("1", lost.variance());
    }

    @Test
    void aLaterMovementMakesTheReconciliationStale() {
        pmc.issue(LOT, move("60"));
        pmc.reconcile(LOT, new Reconcile(BATCH, dec("60"), null, null));
        pmc.issue(LOT, move("5"));
        assertEquals("RECALCULATION_REQUIRED", stored.getStatus());
    }

    @Test
    void aLotThatWasNeverIssuedCannotBeReconciled() {
        assertStatus(409, () -> pmc.reconcile(LOT, new Reconcile(BATCH, dec("0"), dec("0"), null)));
    }
}
