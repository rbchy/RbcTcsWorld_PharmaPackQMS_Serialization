package com.pharmapack.qms.batch;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.product.*;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class BatchServiceTest {

    private static final LocalDate MADE = LocalDate.of(2026, 9, 1), EXPIRES = MADE.plusYears(2);

    private final BatchRepository batches = mock(BatchRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final AuditTrailService audit = mock(AuditTrailService.class);
    private final BatchService service = new BatchService(batches, products, audit);
    private Batch stored;

    @BeforeEach
    void setUp() {
        when(products.findById(1L)).thenReturn(Optional.of(Product.builder().id(1L).productCode("P-1").productName("Tablet").build()));
        when(batches.save(any())).thenAnswer(i -> { stored = i.getArgument(0); stored.setId(5L); return stored; });
        when(batches.findWithProduct(5L)).thenAnswer(i -> Optional.ofNullable(stored));
    }

    private void refused(String number, Long product, String lot, LocalDate made, LocalDate expires) {
        assertThrows(IllegalArgumentException.class, () -> service.create(number, product, lot == null ? null : new BigDecimal(lot), made, expires));
        verify(batches, never()).save(any());
    }

    @Test
    void aNewBatchStartsAsCreatedAndIsAudited() {
        BatchResponse b = service.create("B-1", 1L, new BigDecimal("500"), MADE, EXPIRES);
        assertEquals(BatchStatus.CREATED, b.batchStatus());
        assertEquals("P-1", b.productCode());
        verify(audit).log("CREATE", "Batch", 5L, "batchNumber", null, "B-1");
    }

    @Test
    void incompleteOrImpossibleDataIsRefused() {
        refused(" ", 1L, "500", MADE, EXPIRES);
        refused("B-1", 1L, null, MADE, EXPIRES);
        refused("B-1", 1L, "0", MADE, EXPIRES);
        refused("B-1", 1L, "500", MADE, MADE.minusDays(1));
        refused("B-1", 9L, "500", MADE, EXPIRES);
    }

    @Test
    void aBatchNumberIsUsedOnce() {
        when(batches.existsByBatchNumber("B-1")).thenReturn(true);
        refused("B-1", 1L, "500", MADE, EXPIRES);
    }

    @Test
    void aStatusChangeKeepsBothValuesInTheAuditTrail() {
        service.create("B-1", 1L, new BigDecimal("500"), MADE, EXPIRES);
        assertEquals(BatchStatus.HOLD, service.status(5L, BatchStatus.HOLD).batchStatus());
        verify(audit).log("STATUS_CHANGE", "Batch", 5L, "batchStatus", BatchStatus.CREATED, BatchStatus.HOLD);
    }
}
