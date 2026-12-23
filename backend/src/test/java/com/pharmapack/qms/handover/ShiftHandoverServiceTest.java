package com.pharmapack.qms.handover;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.batch.Batch;
import com.pharmapack.qms.esignature.SignatureService;
import com.pharmapack.qms.handover.ShiftHandoverService.*;
import com.pharmapack.qms.master.PackagingLine;
import com.pharmapack.qms.production.*;
import com.pharmapack.qms.shipper.ShipperNumbers;
import com.pharmapack.qms.workforce.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.function.Executable;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ShiftHandoverServiceTest {

    private final ShiftHandoverRepository handovers = mock(ShiftHandoverRepository.class);
    private final ProductionRunRepository runs = mock(ProductionRunRepository.class);
    private final ProductionEntryRepository entries = mock(ProductionEntryRepository.class);
    private final ShiftRepository shifts = mock(ShiftRepository.class);
    private final ShipperNumbers shippers = mock(ShipperNumbers.class);
    private final UserRepository users = mock(UserRepository.class);
    private final SignatureService signatures = mock(SignatureService.class);
    private final ShiftHandoverService service = new ShiftHandoverService(handovers, runs, entries, shifts, shippers, users, mock(AuditTrailService.class), signatures);

    private final User outgoing = User.builder().id(1L).username("out").fullName("Outgoing").build();
    private final User incoming = User.builder().id(2L).username("in").fullName("Incoming").build();
    private final ProductionRun run = ProductionRun.builder().id(9L).status("IN_PROGRESS").line(new PackagingLine())
            .batch(Batch.builder().id(1L).batchNumber("B-1").build()).build();
    private final List<ProductionEntry> recorded = new ArrayList<>();
    private final List<ShiftHandover> stored = new ArrayList<>();

    @BeforeEach
    void setUp() {
        for (long id = 1; id <= 3; id++) when(shifts.findById(id)).thenReturn(Optional.of(new Shift(id, "S" + id, "Shift " + id, "07:00", "15:00")));
        when(users.findById(1L)).thenReturn(Optional.of(outgoing));
        when(users.findById(2L)).thenReturn(Optional.of(incoming));
        when(runs.findForUpdate(9L)).thenReturn(Optional.of(run));
        when(entries.findByProductionRunIdAndIdGreaterThanOrderByIdAsc(eq(9L), anyLong()))
                .thenAnswer(i -> recorded.stream().filter(e -> e.getId() > i.<Long>getArgument(1)).toList());
        when(handovers.save(any())).thenAnswer(i -> {
            ShiftHandover h = i.getArgument(0);
            if (h.getId() == null) { h.setId(stored.size() + 1L); stored.add(h); }
            return h;
        });
        when(handovers.findById(any())).thenAnswer(i -> stored.stream().filter(h -> h.getId().equals(i.getArgument(0))).findFirst());
        when(handovers.findFirstByProductionRunIdOrderByIdDesc(9L)).thenAnswer(i -> stored.isEmpty() ? Optional.empty() : Optional.of(stored.getLast()));
    }

    @AfterEach
    void tearDown() { TestLogin.clear(); }

    private void produce(String produced, String good, String reject) {
        ProductionEntry e = new ProductionEntry();
        e.setId(recorded.size() + 1L);
        e.setQuantityProduced(new BigDecimal(produced));
        e.setQuantityGood(new BigDecimal(good));
        e.setQuantityReject(new BigDecimal(reject));
        recorded.add(e);
    }

    private ShiftHandoverResponse handOver(long from, long to) {
        TestLogin.as(outgoing, "SUPERVISOR");
        return service.handOver(new HandOver(9L, from, to, EquipmentCondition.RUNNING, "None", null));
    }

    private ShiftHandoverResponse accept(Long id) {
        TestLogin.as(incoming, "SUPERVISOR");
        return service.accept(id, new Accept(null));
    }

    private static void assertRefused(Executable call) {
        assertEquals(409, assertThrows(ResponseStatusException.class, call).getStatusCode().value());
    }

    @Test
    void eachShiftHandsOverOnlyItsOwnOutput() {
        produce("100", "98", "2");
        produce("50", "50", "0");
        when(shippers.lastNumber(1L)).thenReturn(40L);
        var first = handOver(1, 2);
        assertEquals(40L, first.lastShipperNumber());
        assertEquals(new BigDecimal("150"), first.quantityProduced());
        assertEquals(new BigDecimal("2"), first.quantityReject());
        accept(first.id());

        produce("70", "69", "1");
        var second = handOver(2, 3);
        assertEquals(new BigDecimal("70"), second.quantityProduced());
        accept(second.id());
        assertEquals(BigDecimal.ZERO, handOver(3, 1).quantityProduced());
    }

    @Test
    void theNextShiftAcceptsOnceAndBothSign() {
        Long id = handOver(1, 2).id();
        assertRefused(() -> { TestLogin.as(outgoing, "SUPERVISOR"); service.accept(id, new Accept(null)); });
        assertEquals(HandoverStatus.ACCEPTED, accept(id).status());
        assertRefused(() -> accept(id));
        verify(signatures).sign("ShiftHandover", id, "HAND_OVER", "Shift 1 to Shift 2");
        verify(signatures).sign("ShiftHandover", id, "ACCEPT", "Handover accepted");
    }

    @Test
    void aSecondHandoverWaitsForTheFirst() {
        handOver(1, 2);
        assertRefused(() -> handOver(1, 2));
    }

    @Test
    void onlyTheShiftThatHasTheRunHandsItOver() {
        accept(handOver(1, 2).id());
        assertRefused(() -> handOver(1, 3));
        assertDoesNotThrow(() -> handOver(2, 3));
    }

    @Test
    void openIssuesAndADifferentShiftAreRequired() {
        TestLogin.as(outgoing, "SUPERVISOR");
        assertThrows(IllegalArgumentException.class, () -> service.handOver(new HandOver(9L, 1L, 2L, EquipmentCondition.RUNNING, " ", null)));
        assertThrows(IllegalArgumentException.class, () -> handOver(1, 1));
        assertTrue(stored.isEmpty());
    }

    @Test
    void aFinishedRunIsNotHandedOver() {
        run.setStatus("COMPLETED");
        assertRefused(() -> handOver(1, 2));
    }
}
