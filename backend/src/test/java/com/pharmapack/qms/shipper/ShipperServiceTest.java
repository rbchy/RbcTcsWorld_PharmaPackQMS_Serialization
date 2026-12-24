package com.pharmapack.qms.shipper;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.handover.*;
import com.pharmapack.qms.label.*;
import com.pharmapack.qms.master.PackagingLine;
import com.pharmapack.qms.production.*;
import com.pharmapack.qms.shipper.ShipperService.*;
import com.pharmapack.qms.workforce.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.function.Executable;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 4 units per carton, 36 cartons per shipper, 10 shippers per hour; a lot of 14,400 units needs 100 shippers. */
class ShipperServiceTest {

    private static final LocalDate DAY = LocalDate.now();

    private final ShipperPlanRepository plans = mock(ShipperPlanRepository.class);
    private final ShipperLogRepository logs = mock(ShipperLogRepository.class);
    private final BatchRepository batches = mock(BatchRepository.class);
    private final ShiftRepository shifts = mock(ShiftRepository.class);
    private final ShiftHandoverRepository handovers = mock(ShiftHandoverRepository.class);
    private final ProductionService production = mock(ProductionService.class);
    private final UserRepository users = mock(UserRepository.class);
    private final PalletRepository pallets = mock(PalletRepository.class);
    private final LabelPrintRepository labels = mock(LabelPrintRepository.class);
    private final ShipperService service = new ShipperService(plans, logs, batches, shifts, handovers, production, users, mock(AuditTrailService.class),
            pallets, labels);

    private final User lead = User.builder().id(1L).username("lead").fullName("Lead").build();
    private final Batch batch = Batch.builder().id(7L).batchNumber("B-7").lotSize(new BigDecimal("14400")).build();
    private final ProductionRun run = ProductionRun.builder().id(9L).batch(batch).line(new PackagingLine()).status("IN_PROGRESS").build();
    private final Map<Long, Shift> shift = new HashMap<>();
    private final List<ShipperLog> stored = new ArrayList<>();
    private ShipperPlan plan;
    private ShiftHandover handover;

    @BeforeEach
    void setUp() {
        TestLogin.as(lead, "OPERATOR");
        for (long id = 1; id <= 3; id++) {
            shift.put(id, new Shift(id, "S" + id, "Shift " + id, "07:00", "15:00"));
            when(shifts.findById(id)).thenReturn(Optional.of(shift.get(id)));
        }
        when(users.findById(1L)).thenReturn(Optional.of(lead));
        when(batches.findById(7L)).thenReturn(Optional.of(batch));
        when(production.requireActive(9L)).thenReturn(run);
        when(plans.findForUpdate(7L)).thenAnswer(i -> Optional.ofNullable(plan));
        when(plans.findByBatchId(7L)).thenAnswer(i -> Optional.ofNullable(plan));
        when(plans.save(any())).thenAnswer(i -> { plan = i.getArgument(0); plan.setId(1L); return plan; });
        when(logs.findByPlanIdOrderByIdAsc(1L)).thenAnswer(i -> List.copyOf(stored));
        when(logs.findById(any())).thenAnswer(i -> stored.stream().filter(l -> l.getId().equals(i.getArgument(0))).findFirst());
        when(logs.save(any())).thenAnswer(i -> {
            ShipperLog l = i.getArgument(0);
            if (l.getId() == null) { l.setId(stored.size() + 1L); stored.add(l); }
            return l;
        });
        when(handovers.findFirstByProductionRunIdOrderByIdDesc(9L)).thenAnswer(i -> Optional.ofNullable(handover));
        service.savePlan(7L, new PlanInput(4, 36, 1L, BigDecimal.TEN));
    }

    @AfterEach
    void tearDown() { TestLogin.clear(); }

    private ShipperTracking log(long shiftId, int hour, long last) { return log(shiftId, DAY, hour, last, 0, null); }

    private ShipperTracking log(long shiftId, LocalDate day, int hour, long last, int voided, String remarks) {
        return service.log(new LogInput(9L, shiftId, day, hour, null, last, voided, remarks));
    }

    private void handedOverTo(long shiftId) {
        handover = new ShiftHandover();
        handover.setToShift(shift.get(shiftId));
        handover.setHandedOverAt(LocalDateTime.now());
    }

    private static void assertRefused(Executable call) {
        assertEquals(409, assertThrows(ResponseStatusException.class, call).getStatusCode().value());
    }

    private static void assertNumber(String expected, BigDecimal actual) { assertEquals(0, new BigDecimal(expected).compareTo(actual), "was " + actual); }

    // ------------------------------------------------------------------ numbering
    @Test
    void theNextShiftStartsAtTheLastNumberPlusOne() {
        log(1, 2, 18);
        assertEquals(38L, log(1, 4, 37).nextNumber());
        handedOverTo(2);
        var t = log(2, 2, 55);
        assertEquals(38L, t.shifts().getLast().firstNumber());
        assertEquals(55L, t.shifts().getLast().lastNumber());
        assertEquals(1L, t.shifts().getFirst().firstNumber());
        assertEquals(37L, t.shifts().getFirst().lastNumber());
        assertEquals(55, t.goodShippers());
        assertEquals(55 * 36, t.cartonsPacked());
        assertEquals(55 * 36 * 4, t.unitsPacked());
        assertEquals(100, t.plannedShippers());
    }

    @Test
    void numberingCanStartAnywhere() {
        service.savePlan(7L, new PlanInput(4, 36, 501L, BigDecimal.TEN));
        assertEquals(501L, log(1, 2, 510).logs().getFirst().firstNumber());
    }

    @Test
    void anEmptyCheckpointUsesNoNumberAndNeedsRemarks() {
        assertThrows(IllegalArgumentException.class, () -> log(1, 2, 0));
        var t = log(1, DAY, 2, 0, 0, "Machine down");
        assertNull(t.logs().getFirst().firstNumber());
        assertEquals(1L, t.nextNumber());
        assertThrows(IllegalArgumentException.class, () -> log(1, DAY, 4, -1, 0, "below"));
    }

    @Test
    void aVoidedShipperKeepsItsNumberButIsNotGoodStock() {
        assertThrows(IllegalArgumentException.class, () -> log(1, DAY, 2, 10, 1, null));
        assertThrows(IllegalArgumentException.class, () -> log(1, DAY, 2, 10, 11, "too many"));
        var t = log(1, DAY, 2, 10, 1, "Crushed");
        assertEquals(9, t.goodShippers());
        assertEquals(11L, t.nextNumber());
    }

    @Test
    void morethanPlannedNeedsRemarks() {
        assertDoesNotThrow(() -> log(1, 2, 100));
        assertThrows(IllegalArgumentException.class, () -> log(1, 4, 101));
        assertDoesNotThrow(() -> log(1, DAY, 4, 101, 0, "Overfill approved"));
    }

    // ------------------------------------------------------------------ standard and efficiency
    @Test
    void efficiencyComparesGoodShippersWithTheStandard() {
        log(1, 2, 18);
        var t = log(1, 4, 40);
        assertNumber("90.0", t.logs().getFirst().efficiencyPercent());
        assertNumber("110.0", t.logs().getLast().efficiencyPercent());
        assertNumber("40", t.shifts().getFirst().standard());
        assertNumber("100.0", t.shifts().getFirst().efficiencyPercent());
    }

    @Test
    void aSkippedCheckpointAndAShortRunAreCountedInHours() {
        assertNumber("40", log(1, 4, 40).logs().getFirst().standard());
        var t = service.log(new LogInput(9L, 1L, DAY, 6, new BigDecimal("0.5"), 45L, 0, null));
        assertNumber("5", t.logs().getLast().standard());
        assertThrows(IllegalArgumentException.class, () -> service.log(new LogInput(9L, 1L, DAY, 8, new BigDecimal("2.5"), 50L, 0, null)));
    }

    // ------------------------------------------------------------------ checkpoints and shifts
    @Test
    void checkpointsOnlyGoForward() {
        log(1, 4, 40);
        assertRefused(() -> log(1, 4, 50));
        assertRefused(() -> log(1, 2, 50));
        assertThrows(IllegalArgumentException.class, () -> log(1, 5, 50));
    }

    @Test
    void anotherShiftLogsOnlyAfterAHandover() {
        log(1, 2, 10);
        assertRefused(() -> log(2, 2, 20));
        handedOverTo(2);
        assertRefused(() -> log(1, 4, 20));
        assertDoesNotThrow(() -> log(2, 2, 20));
    }

    @Test
    void theSameShiftContinuesOnTheNextDay() {
        log(1, DAY.minusDays(1), 8, 70, 0, null);
        assertEquals(71L, log(1, DAY, 2, 80, 0, null).shifts().getLast().firstNumber());
        assertRefused(() -> log(1, DAY.minusDays(1), 10, 90, 0, null));
    }

    // ------------------------------------------------------------------ plan and correction
    @Test
    void thePlanIsFixedOnceShippersAreLogged() {
        log(1, 2, 10);
        assertRefused(() -> service.savePlan(7L, new PlanInput(6, 36, 1L, BigDecimal.TEN)));
    }

    @Test
    void loggingNeedsAPlan() {
        plan = null;
        assertRefused(() -> log(1, 2, 10));
    }

    @Test
    void onlyTheNewestEntryIsCorrected() {
        log(1, 2, 10);
        log(1, 4, 200 - 100);
        assertRefused(() -> service.correct(1L, new Correction(12L, 0, "typo")));
        assertThrows(IllegalArgumentException.class, () -> service.correct(2L, new Correction(20L, 0, " ")));
        assertEquals(21L, service.correct(2L, new Correction(20L, 0, "Typing error")).nextNumber());
    }

    @Test
    void aSignedHandoverFreezesTheFigures() {
        log(1, 2, 10);
        handedOverTo(2);
        assertRefused(() -> service.correct(1L, new Correction(12L, 0, "too late")));
    }

    @Test
    void shippersOnAPalletStayLogged() {
        log(1, 2, 10);
        Pallet p = new Pallet();
        p.setPalletNumber(1);
        p.setFirstShipper(1L);
        p.setLastShipper(8L);
        p.setVoided(0);
        when(pallets.findByBatchIdOrderByPalletNumberAsc(7L)).thenReturn(List.of(p));
        assertRefused(() -> service.correct(1L, new Correction(7L, 0, "Miscounted")));
        assertEquals(9L, service.correct(1L, new Correction(8L, 0, "Miscounted")).nextNumber());
    }
}
