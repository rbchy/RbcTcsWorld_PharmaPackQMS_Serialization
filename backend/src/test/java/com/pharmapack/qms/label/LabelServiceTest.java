package com.pharmapack.qms.label;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.label.LabelService.*;
import com.pharmapack.qms.product.Product;
import com.pharmapack.qms.shipper.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.function.Executable;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 10 units per carton, 10 cartons per shipper, 20 shippers planned, 12 packed of which 1 is voided. */
class LabelServiceTest {

    private final PalletRepository pallets = mock(PalletRepository.class);
    private final LabelPrintRepository prints = mock(LabelPrintRepository.class);
    private final ShipperPlanRepository plans = mock(ShipperPlanRepository.class);
    private final ShipperService shippers = mock(ShipperService.class);
    private final BatchRepository batches = mock(BatchRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final LabelService service = new LabelService(pallets, prints, plans, shippers, batches, users, mock(AuditTrailService.class));

    private final User lead = User.builder().id(1L).username("lead").fullName("Lead").build();
    private final Batch batch = Batch.builder().id(7L).batchNumber("B-7").lotSize(new BigDecimal("2000"))
            .product(Product.builder().id(1L).productCode("P-1").productName("Tablet").build()).build();
    private final List<Pallet> stacked = new ArrayList<>();
    private final List<LabelPrint> printed = new ArrayList<>();

    @BeforeEach
    void setUp() {
        TestLogin.as(lead, "OPERATOR");
        when(users.findById(1L)).thenReturn(Optional.of(lead));
        when(batches.findWithProduct(7L)).thenReturn(Optional.of(batch));
        when(plans.findForUpdate(7L)).thenReturn(Optional.of(new ShipperPlan()));
        when(shippers.get(7L)).thenReturn(new ShipperTracking(7L, new ShipperTracking.Plan(10, 10, 1, BigDecimal.ONE), 13L, 20, 11, 1, 110, 1100, List.of(), List.of()));
        when(prints.findByBatchIdOrderByIdAsc(7L)).thenReturn(printed);
        when(prints.save(any())).thenAnswer(i -> { LabelPrint p = i.getArgument(0); p.setId(printed.size() + 1L); printed.add(p); return p; });
        when(pallets.findByBatchIdOrderByPalletNumberAsc(7L)).thenReturn(stacked);
        when(pallets.findById(any())).thenAnswer(i -> stacked.stream().filter(p -> p.getId().equals(i.getArgument(0))).findFirst());
        when(pallets.save(any())).thenAnswer(i -> {
            Pallet p = i.getArgument(0);
            if (p.getId() == null) { p.setId(stacked.size() + 1L); stacked.add(p); }
            return p;
        });
    }

    @AfterEach
    void tearDown() { TestLogin.clear(); }

    private BatchLabels.Job print(long first, long last, Long units, String reason) {
        return service.printShippers(7L, new ShipperLabels(first, last, units, null, reason));
    }

    private BatchLabels pallet(long last, int voided) { return service.createPallet(7L, new PalletInput(last, voided, null)); }

    private static void assertRefused(int code, Executable call) {
        assertEquals(code, assertThrows(ResponseStatusException.class, call).getStatusCode().value());
    }

    // ------------------------------------------------------------------ labels
    @Test
    void everyShipperGetsItsOwnCode() {
        var job = print(1, 3, null, null);
        assertEquals(List.of("S7-000001", "S7-000002", "S7-000003"), job.labels().stream().map(BatchLabels.Label::code).toList());
        assertEquals(100, job.labels().getFirst().units());
        assertEquals(4, job.state().nextShipperLabel());
    }

    @Test
    void aSecondLabelNeedsAReason() {
        print(1, 5, null, null);
        assertThrows(IllegalArgumentException.class, () -> print(5, 8, null, " "));
        assertEquals(1, printed.size());
        print(5, 8, null, "Printer jam");
        assertTrue(printed.getLast().isReprint());
    }

    @Test
    void labelsBeyondThePlanNeedAReason() {
        assertThrows(IllegalArgumentException.class, () -> print(20, 21, null, null));
        assertFalse(print(20, 21, null, "Voided shippers replaced").state().prints().getFirst().reprint());
    }

    @Test
    void wrongNumbersAndQuantitiesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> print(0, 2, null, null));
        assertThrows(IllegalArgumentException.class, () -> print(3, 2, null, null));
        assertThrows(IllegalArgumentException.class, () -> print(1, 201, null, "many"));
        assertThrows(IllegalArgumentException.class, () -> print(1, 2, 50L, null));
        assertThrows(IllegalArgumentException.class, () -> print(1, 1, 101L, null));
    }

    @Test
    void aClosedLotGetsNoNewShipperLabels() {
        print(1, 5, null, null);
        batch.setBatchStatus(BatchStatus.PACKAGING_COMPLETED);
        assertRefused(409, () -> print(6, 6, null, null));
        assertDoesNotThrow(() -> print(5, 5, null, "Damaged"));
        batch.setBatchStatus(BatchStatus.HOLD);
        assertRefused(409, () -> print(5, 5, null, "Damaged"));
    }

    @Test
    void labelsNeedAPackingPlan() {
        when(plans.findForUpdate(7L)).thenReturn(Optional.empty());
        assertRefused(409, () -> print(1, 1, null, null));
    }

    // ------------------------------------------------------------------ pallets
    @Test
    void palletsFollowEachOther() {
        assertEquals(7, pallet(6, 0).nextPalletFirst());
        var s = pallet(12, 1);
        assertEquals(5, s.pallets().getLast().shippers());
        assertEquals(500, s.pallets().getLast().units());
        assertEquals(11, s.palletisedShippers());
    }

    @Test
    void onlyPackedShippersAndRecordedVoidsCount() {
        assertRefused(409, () -> pallet(13, 0));
        assertRefused(409, () -> pallet(12, 2));
        assertThrows(IllegalArgumentException.class, () -> pallet(0, 0));
        assertTrue(stacked.isEmpty());
    }

    @Test
    void aPartShipperLowersTheQuantityOfItsPallet() {
        print(1, 12, null, null);
        print(12, 12, 30L, "Last shipper is part full");
        assertEquals(1130, pallet(12, 0).pallets().getFirst().units());
    }

    @Test
    void onlyTheNewestPalletIsCorrected() {
        pallet(4, 0);
        pallet(8, 0);
        assertRefused(409, () -> service.correctPallet(1L, new PalletInput(3L, 0, "Miscounted")));
        assertThrows(IllegalArgumentException.class, () -> service.correctPallet(2L, new PalletInput(7L, 0, null)));
        assertEquals(8, service.correctPallet(2L, new PalletInput(7L, 0, "Miscounted")).nextPalletFirst());
    }

    @Test
    void aPalletLabelIsReprintedWithAReason() {
        pallet(6, 0);
        assertEquals("P7-1", service.printPallet(1L, new PalletLabel(null, null)).labels().getFirst().code());
        assertThrows(IllegalArgumentException.class, () -> service.printPallet(1L, new PalletLabel(null, null)));
        assertTrue(service.printPallet(1L, new PalletLabel(null, "Torn")).state().prints().getLast().reprint());
    }

    // ------------------------------------------------------------------ scanning
    @Test
    void aScannedCodeTellsWhereTheShipperIs() {
        print(1, 14, null, null);
        pallet(6, 0);
        var s = service.scan(" s7-000005 ");
        assertEquals(1, s.palletNumber());
        assertTrue(s.packed());
        assertFalse(service.scan("S7-000014").packed());
        assertNull(service.scan("S7-000014").palletNumber());
        for (String wrong : List.of("S7-000015", "S8-000001", "P7-1", "hello")) assertRefused(404, () -> service.scan(wrong));
    }
}
