package com.pharmapack.qms.report;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.closing.*;
import com.pharmapack.qms.deviation.DeviationRepository;
import com.pharmapack.qms.master.Material;
import com.pharmapack.qms.pmc.*;
import com.pharmapack.qms.product.Product;
import com.pharmapack.qms.production.ProductionEntryRepository;
import com.pharmapack.qms.shipper.*;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReportServiceTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);

    private final BatchRepository batches = mock(BatchRepository.class);
    private final LotClosingRepository closings = mock(LotClosingRepository.class);
    private final ShipperLogRepository shipperLogs = mock(ShipperLogRepository.class);
    private final ShipperService shippers = mock(ShipperService.class);
    private final MaterialTransactionRepository movements = mock(MaterialTransactionRepository.class);
    private final MaterialReconciliationRepository reconciliations = mock(MaterialReconciliationRepository.class);
    private final AuditTrailService audit = mock(AuditTrailService.class);
    private final ReportService service = new ReportService(batches, mock(ProductionEntryRepository.class), closings, mock(DeviationRepository.class),
            shipperLogs, shippers, movements, reconciliations, audit);

    private final Product product = Product.builder().id(1L).productCode("P-1").productName("Tablet").build();
    private final Batch dated = Batch.builder().id(1L).batchNumber("B-1").product(product).lotSize(BigDecimal.TEN).manufacturingDate(DAY).build();
    private final Batch undated = Batch.builder().id(2L).batchNumber("B-2").product(product).lotSize(BigDecimal.TEN).build();
    private MaterialLot lot;

    @BeforeEach
    void setUp() {
        when(batches.findAllWithProduct()).thenReturn(List.of(undated, dated));
        when(batches.findWithProduct(1L)).thenReturn(Optional.of(dated));
        Material carton = new Material();
        carton.setMaterialCode("CTN");
        lot = MaterialLot.builder().id(5L).lotNumber("ML-5").material(carton).build();
        when(movements.findByBatchIsNotNullOrderByIdAsc()).thenReturn(List.of(move(TransactionType.ISSUE, "100", DAY), move(TransactionType.ISSUE, "20", DAY.plusDays(1)),
                move(TransactionType.RETURN, "15", DAY.plusDays(2))));
    }

    private MaterialTransaction move(TransactionType type, String quantity, LocalDate day) {
        return MaterialTransaction.builder().batch(dated).materialLot(lot).transactionType(type).quantity(new BigDecimal(quantity)).performedAt(day.atTime(9, 0)).build();
    }

    private static Object value(Report r, int row, String column) {
        for (int c = 0; c < r.columns().size(); c++) if (r.columns().get(c).name().equals(column)) return r.rows().get(row).get(c);
        throw new AssertionError("No column " + column);
    }

    @Test
    void everyRowHasOneCellPerColumn() {
        when(shipperLogs.batchesPackedBetween(any(), any())).thenReturn(List.of(1L));
        when(shippers.get(1L)).thenReturn(packedOn(DAY));
        for (ReportType t : ReportType.values()) {
            Report r = service.get(t.slug(), null, null);
            r.rows().forEach(row -> assertEquals(r.columns().size(), row.size(), t.name()));
        }
    }

    @Test
    void thePeriodIncludesBothDaysAndLeavesOutUndatedBatches() {
        assertEquals(2, service.get("batches", null, null).rows().size());
        Report r = service.get("batches", DAY, DAY);
        assertEquals(1, r.rows().size());
        assertEquals("B-1", value(r, 0, "Batch"));
        assertTrue(service.get("batches", DAY.plusDays(1), null).rows().isEmpty());
    }

    @Test
    void theLastDayOfTheYieldPeriodCountsUntilMidnight() {
        service.get("yield", DAY, DAY);
        verify(closings).findByClosedAtGreaterThanEqualAndClosedAtLessThanOrderByClosedAtAsc(DAY.atStartOfDay(), DAY.plusDays(1).atStartOfDay());
    }

    @Test
    void issuedMaterialIsListedBeforeItIsReconciled() {
        Report r = service.get("materials", DAY, DAY);
        assertEquals(1, r.rows().size());
        assertEquals(new BigDecimal("120"), value(r, 0, "Issued"));
        assertEquals(new BigDecimal("15"), value(r, 0, "Returned"));
        assertNull(value(r, 0, "Used"));
        assertEquals("NOT_RECONCILED", value(r, 0, "Reconciliation"));
    }

    @Test
    void outdatedReconciliationFiguresAreNotReported() {
        MaterialReconciliation m = new MaterialReconciliation();
        m.setBatch(dated);
        m.setMaterialLot(lot);
        m.setUsedQuantity(BigDecimal.TEN);
        m.setStatus("RECONCILED");
        when(reconciliations.findAll()).thenReturn(List.of(m));
        assertEquals(BigDecimal.TEN, value(service.get("materials", null, null), 0, "Used"));
        m.setStatus("RECALCULATION_REQUIRED");
        assertNull(value(service.get("materials", null, null), 0, "Used"));
    }

    private static ShipperTracking packedOn(LocalDate... days) {
        var shifts = Arrays.stream(days).map(d -> new ShipperTracking.Period(9L, "L-1", 1L, "Morning", d, 1L, 18L, 0, 18, BigDecimal.valueOf(20), BigDecimal.valueOf(90))).toList();
        return new ShipperTracking(1L, null, null, 0, 0, 0, 0, 0, shifts, List.of());
    }

    @Test
    void onlyShiftsOfThePeriodAreListed() {
        when(shipperLogs.batchesPackedBetween(DAY, DAY)).thenReturn(List.of(1L));
        when(shippers.get(1L)).thenReturn(packedOn(DAY.minusDays(1), DAY));
        Report r = service.get("shippers", DAY, DAY);
        assertEquals(1, r.rows().size());
        assertEquals(DAY, value(r, 0, "Work date"));
    }

    @Test
    void anExportIsAudited() {
        assertTrue(service.excel("all", DAY, null).length > 0);
        verify(audit).log("EXPORT", "Report", "all", "period", null, "from 2026-12-01");
        service.get("yield", null, null);
        verifyNoMoreInteractions(audit);
    }

    @Test
    void aWrongRequestIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> service.get("all", null, null));
        assertThrows(IllegalArgumentException.class, () -> service.excel("salaries", null, null));
        assertThrows(IllegalArgumentException.class, () -> service.get("yield", DAY, DAY.minusDays(1)));
        verifyNoInteractions(audit);
    }
}
