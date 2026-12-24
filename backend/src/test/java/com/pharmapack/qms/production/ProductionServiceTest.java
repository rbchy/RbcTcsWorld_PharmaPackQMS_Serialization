package com.pharmapack.qms.production;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.clearance.LineClearanceService;
import com.pharmapack.qms.common.Checks;
import com.pharmapack.qms.handover.*;
import com.pharmapack.qms.ipc.HourlyCheckRule;
import com.pharmapack.qms.master.*;
import com.pharmapack.qms.product.Product;
import com.pharmapack.qms.production.ProductionService.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.function.Executable;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ProductionServiceTest {

    private final ProductionRunRepository runs = mock(ProductionRunRepository.class);
    private final ProductionEntryRepository entries = mock(ProductionEntryRepository.class);
    private final BatchRepository batches = mock(BatchRepository.class);
    private final LineRepository lines = mock(LineRepository.class);
    private final ShiftHandoverRepository handovers = mock(ShiftHandoverRepository.class);
    private final LineClearanceService clearance = mock(LineClearanceService.class);
    private final HourlyCheckRule hourlyCheck = mock(HourlyCheckRule.class);
    private final ProductionService service = new ProductionService(runs, entries, batches, lines, mock(EquipmentRepository.class),
            handovers, clearance, hourlyCheck, mock(AuditTrailService.class));

    private final Batch batch = Batch.builder().id(1L).batchNumber("B-1").product(new Product()).build();
    private final PackagingLine line = new PackagingLine();
    private ProductionRun run;

    @BeforeEach
    void setUp() {
        line.setId(2L);
        line.setLineCode("LINE-02");
        run = ProductionRun.builder().id(9L).batch(batch).line(line).status("IN_PROGRESS").build();
        when(batches.findById(1L)).thenReturn(Optional.of(batch));
        when(lines.findForUpdate(2L)).thenReturn(Optional.of(line));
        when(runs.findForUpdate(9L)).thenAnswer(i -> Optional.of(run));
        when(runs.save(any())).thenAnswer(i -> i.getArgument(0));
        when(entries.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private static void assertRefused(Executable call) {
        assertEquals(409, assertThrows(ResponseStatusException.class, call).getStatusCode().value());
    }

    private static EntryCreate entry(String produced, String good, String reject) {
        return new EntryCreate(9L, new BigDecimal(produced), new BigDecimal(good), new BigDecimal(reject), null, null);
    }

    @Test
    void aRunNeedsAClearedLine() {
        doThrow(Checks.conflict("not cleared")).when(clearance).requireCleared(batch, line);
        assertRefused(() -> service.start(new RunCreate(1L, 2L, null)));
        verify(runs, never()).save(any());
    }

    @Test
    void aLineRunsOneBatchAtATime() {
        when(runs.findFirstByLineIdAndStatus(2L, "IN_PROGRESS")).thenReturn(Optional.of(run));
        assertRefused(() -> service.start(new RunCreate(1L, 2L, null)));
        when(runs.findFirstByLineIdAndStatus(2L, "IN_PROGRESS")).thenReturn(Optional.empty());
        assertEquals("IN_PROGRESS", service.start(new RunCreate(1L, 2L, null)).status());
    }

    @Test
    void goodPlusRejectCannotExceedProduced() {
        assertThrows(IllegalArgumentException.class, () -> service.record(entry("100", "99", "2")));
        assertDoesNotThrow(() -> service.record(entry("100", "98", "2")));
    }

    @Test
    void aFinishedRunIsClosed() {
        when(entries.existsByProductionRunId(9L)).thenReturn(true);
        var r = service.finish(9L, new Finish(null));
        assertEquals("COMPLETED", r.status());
        assertNotNull(r.endedAt());
        assertRefused(() -> service.record(entry("1", "1", "0")));
        assertRefused(() -> service.finish(9L, new Finish(null)));
    }

    @Test
    void anEmptyRunIsFinishedOnlyWithRemarks() {
        assertThrows(IllegalArgumentException.class, () -> service.finish(9L, new Finish(" ")));
        assertEquals("COMPLETED", service.finish(9L, new Finish("Started by mistake")).status());
    }

    @Test
    void nothingHappensWhileAHandoverWaits() {
        when(handovers.existsByProductionRunIdAndStatus(9L, HandoverStatus.PENDING)).thenReturn(true);
        assertRefused(() -> service.record(entry("1", "1", "0")));
        assertRefused(() -> service.finish(9L, new Finish("end")));
        assertEquals("IN_PROGRESS", run.getStatus());
    }

    @Test
    void entriesWaitForAPassedAndTimelyCheck() {
        doThrow(Checks.conflict("failed")).when(hourlyCheck).requirePassed(run);
        assertRefused(() -> service.record(entry("10", "10", "0")));
        reset(hourlyCheck);
        doThrow(Checks.conflict("overdue")).when(hourlyCheck).requireInTime(run);
        assertRefused(() -> service.record(entry("10", "10", "0")));
        verify(entries, never()).save(any());
    }

    @Test
    void aRunWithEntriesIsNotFinishedWhileACheckIsOverdue() {
        when(entries.existsByProductionRunId(9L)).thenReturn(true);
        doThrow(Checks.conflict("overdue")).when(hourlyCheck).requireInTime(run);
        assertRefused(() -> service.finish(9L, new Finish("Done")));
        assertEquals("IN_PROGRESS", run.getStatus());
    }
}
