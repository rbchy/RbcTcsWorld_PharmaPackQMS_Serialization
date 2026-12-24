package com.pharmapack.qms.ipc;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.batch.Batch;
import com.pharmapack.qms.ipc.InProcessCheckService.Record;
import com.pharmapack.qms.master.PackagingLine;
import com.pharmapack.qms.production.*;
import org.junit.jupiter.api.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Seal, print and count every hour: 60 minutes, and 15 minutes of grace. */
class HourlyCheckTest {

    private final InProcessCheckRepository checks = mock(InProcessCheckRepository.class);
    private final HourlyCheckRule rule = new HourlyCheckRule(checks, 60, 15);
    private final ProductionService production = mock(ProductionService.class);
    private final UserRepository users = mock(UserRepository.class);
    private final InProcessCheckService service = new InProcessCheckService(checks, rule, production, mock(ProductionRunRepository.class), users, mock(AuditTrailService.class));
    private final User operator = User.builder().id(1L).username("operator").fullName("Operator").build();
    private ProductionRun run;
    private InProcessCheck last;

    @BeforeEach
    void setUp() {
        run = startedMinutesAgo(5);
        when(production.requireActive(9L)).thenAnswer(i -> run);
        when(users.findById(1L)).thenReturn(Optional.of(operator));
        when(checks.findFirstByProductionRunIdOrderByIdDesc(9L)).thenAnswer(i -> Optional.ofNullable(last));
        when(checks.save(any())).thenAnswer(i -> last = i.getArgument(0));
        TestLogin.as(operator, "OPERATOR");
    }

    @AfterEach
    void tearDown() { TestLogin.clear(); }

    private static ProductionRun startedMinutesAgo(int minutes) {
        PackagingLine line = new PackagingLine();
        line.setLineCode("LINE-01");
        return ProductionRun.builder().id(9L).batch(Batch.builder().id(1L).batchNumber("B-1").build()).line(line).status("IN_PROGRESS")
                .startedAt(LocalDateTime.now().minusMinutes(minutes)).build();
    }

    private InProcessCheckResponse check(boolean seal, boolean print, int counted, String remarks) {
        return service.record(new Record(9L, seal, print, 144, counted, remarks));
    }

    @Test
    void sealPrintAndCountMustAllBeGood() {
        assertEquals("PASS", check(true, true, 144, null).result());
        assertEquals("FAIL", check(false, true, 144, "Weak seal").result());
        assertEquals("FAIL", check(true, false, 144, "Expiry unreadable").result());
        assertEquals("FAIL", check(true, true, 143, "One short").result());
        assertEquals("FAIL", check(true, true, 145, "One too many").result());
    }

    @Test
    void aFailedCheckNeedsRemarksAndStopsTheEntriesUntilAPassedOne() {
        assertThrows(IllegalArgumentException.class, () -> check(false, true, 144, " "));
        check(false, true, 144, "Weak seal");
        assertThrows(ResponseStatusException.class, () -> rule.requirePassed(run));
        check(true, true, 144, null);
        assertDoesNotThrow(() -> rule.requirePassed(run));
    }

    @Test
    void theCheckIsDueAnHourAfterTheStartAndAfterTheLastOne() {
        run = startedMinutesAgo(74);
        assertDoesNotThrow(() -> rule.requireInTime(run));
        run = startedMinutesAgo(76);
        assertThrows(ResponseStatusException.class, () -> rule.requireInTime(run));
        assertThrows(IllegalArgumentException.class, () -> check(true, true, 144, null), "A late check says why");
        assertEquals(16, check(true, true, 144, "Line stood still").minutesLate());
        assertDoesNotThrow(() -> rule.requireInTime(run));
    }

    @Test
    void aRunFromBeforeTheChecksExistedIsLeftAlone() {
        run = startedMinutesAgo(500);
        run.setIpcRequired(false);
        assertDoesNotThrow(() -> rule.requireInTime(run));
        assertDoesNotThrow(() -> rule.requirePassed(run));
    }

    @Test
    void theCheckCarriesTheNameOfTheLoggedInPerson() { assertEquals("Operator", check(true, true, 144, null).checkedBy()); }
}
