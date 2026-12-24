package com.pharmapack.qms.clearance;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.cleaning.CleaningService;
import com.pharmapack.qms.clearance.LineClearanceService.*;
import com.pharmapack.qms.esignature.SignatureService;
import com.pharmapack.qms.master.*;
import com.pharmapack.qms.production.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LineClearanceServiceTest {

    private final LineClearanceRepository clearances = mock(LineClearanceRepository.class);
    private final BatchRepository batches = mock(BatchRepository.class);
    private final LineRepository lines = mock(LineRepository.class);
    private final ProductionRunRepository runs = mock(ProductionRunRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final SignatureService signatures = mock(SignatureService.class);
    private final CleaningService cleaning = mock(CleaningService.class);
    private final LineClearanceService service = new LineClearanceService(clearances, batches, lines, runs, users, mock(AuditTrailService.class), signatures, cleaning);

    private final User lead = User.builder().id(1L).username("lead").fullName("Lead").build();
    private final User qa = User.builder().id(2L).username("qa").fullName("QA").build();
    private final Batch batch = Batch.builder().id(7L).batchNumber("B-7").lotSize(BigDecimal.TEN).build();
    private final Batch other = Batch.builder().id(8L).batchNumber("B-8").lotSize(BigDecimal.TEN).build();
    private final PackagingLine line = new PackagingLine();
    private final List<LineClearance> stored = new ArrayList<>();

    @BeforeEach
    void setUp() {
        line.setId(3L);
        line.setLineCode("LINE-03");
        when(batches.findById(7L)).thenReturn(Optional.of(batch));
        when(batches.findById(8L)).thenReturn(Optional.of(other));
        when(lines.findForUpdate(3L)).thenReturn(Optional.of(line));
        when(users.findById(1L)).thenReturn(Optional.of(lead));
        when(users.findById(2L)).thenReturn(Optional.of(qa));
        when(clearances.save(any())).thenAnswer(i -> {
            LineClearance c = i.getArgument(0);
            if (c.getId() == null) { c.setId(stored.size() + 1L); stored.add(c); }
            return c;
        });
        when(clearances.findById(any())).thenAnswer(i -> stored.stream().filter(c -> c.getId().equals(i.getArgument(0))).findFirst());
        when(clearances.findFirstByLineIdOrderByIdDesc(3L)).thenAnswer(i -> stored.isEmpty() ? Optional.empty() : Optional.of(stored.getLast()));
        TestLogin.as(lead, "OPERATOR");
    }

    @AfterEach
    void tearDown() { TestLogin.clear(); }

    // ------------------------------------------------------------------ helpers
    private static List<Answer> answers(CheckResult firstItem, String remarks) {
        List<Answer> all = new ArrayList<>();
        for (ClearanceCheckItem i : ClearanceCheckItem.values()) all.add(new Answer(i, CheckResult.PASS, null, null));
        all.set(0, new Answer(ClearanceCheckItem.values()[0], firstItem, null, remarks));
        return all;
    }

    private LineClearanceResponse perform(Batch b) {
        TestLogin.as(lead, "OPERATOR");
        return service.perform(new Perform(b.getId(), 3L, answers(CheckResult.PASS, null), null));
    }

    private LineClearanceResponse decide(Long id, Decision decision) {
        TestLogin.as(qa, "QA");
        return service.decide(id, new Decide(decision, "Checked at the line"));
    }

    private static void assertRefused(int code, Executable call) {
        assertEquals(code, assertThrows(ResponseStatusException.class, call).getStatusCode().value());
    }

    // ------------------------------------------------------------------ checklist
    @Test
    void aCompleteChecklistWaitsForQa() {
        var r = perform(batch);
        assertEquals(ClearanceStatus.PENDING, r.status());
        assertEquals(ClearanceCheckItem.values().length, r.checks().size());
        assertEquals("lead", r.performedByUsername());
    }

    @Test
    void aFailedItemFailsTheClearance() {
        assertEquals(ClearanceStatus.FAILED, service.perform(new Perform(7L, 3L, answers(CheckResult.FAIL, "Two cartons found"), null)).status());
        assertRefused(409, () -> decide(1L, Decision.APPROVE));
    }

    @ParameterizedTest
    @EnumSource(value = CheckResult.class, names = {"FAIL", "NA"})
    void failAndNotApplicableNeedRemarks(CheckResult result) {
        assertThrows(IllegalArgumentException.class, () -> service.perform(new Perform(7L, 3L, answers(result, " "), null)));
        assertTrue(stored.isEmpty());
    }

    @Test
    void everyItemMustBeAnsweredOnce() {
        List<Answer> missing = answers(CheckResult.PASS, null);
        missing.removeLast();
        assertThrows(IllegalArgumentException.class, () -> service.perform(new Perform(7L, 3L, missing, null)));
        List<Answer> twice = answers(CheckResult.PASS, null);
        twice.add(twice.getFirst());
        assertThrows(IllegalArgumentException.class, () -> service.perform(new Perform(7L, 3L, twice, null)));
        assertThrows(IllegalArgumentException.class, () -> service.perform(new Perform(7L, 3L, null, null)));
    }

    // ------------------------------------------------------------------ QA decision
    @Test
    void qaApprovesOnceWithASignature() {
        Long id = perform(batch).id();
        assertEquals(ClearanceStatus.APPROVED, decide(id, Decision.APPROVE).status());
        verify(signatures).sign("LineClearance", id, "APPROVE", "Checked at the line");
        assertRefused(409, () -> decide(id, Decision.REJECT));
    }

    @Test
    void nobodyApprovesTheirOwnClearance() {
        TestLogin.as(qa, "QA");
        Long id = service.perform(new Perform(7L, 3L, answers(CheckResult.PASS, null), null)).id();
        assertRefused(409, () -> decide(id, Decision.APPROVE));
        verifyNoInteractions(signatures);
    }

    @Test
    void anOperatorCannotApprove() {
        Long id = perform(batch).id();
        assertRefused(403, () -> service.decide(id, new Decide(Decision.APPROVE, "ok")));
    }

    @Test
    void anOutdatedClearanceCannotBeApproved() {
        Long old = perform(batch).id();
        perform(other);
        assertRefused(409, () -> decide(old, Decision.APPROVE));
        assertEquals(ClearanceStatus.REJECTED, decide(old, Decision.REJECT).status());
    }

    // ------------------------------------------------------------------ production gate
    @Test
    void aLineWithARunningBatchCannotBeCleared() {
        when(runs.findFirstByLineIdAndStatus(3L, "IN_PROGRESS")).thenReturn(Optional.of(ProductionRun.builder().id(4L).batch(other).line(line).build()));
        assertRefused(409, () -> perform(batch));
        assertTrue(stored.isEmpty());
    }

    @Test
    void productionNeedsAnApprovedClearance() {
        assertRefused(409, () -> service.requireCleared(batch, line));
        Long id = perform(batch).id();
        assertRefused(409, () -> service.requireCleared(batch, line));
        decide(id, Decision.APPROVE);
        assertDoesNotThrow(() -> service.requireCleared(batch, line));
    }

    @Test
    void clearingTheLineForAnotherBatchEndsTheEarlierApproval() {
        decide(perform(batch).id(), Decision.APPROVE);
        decide(perform(other).id(), Decision.APPROVE);
        assertRefused(409, () -> service.requireCleared(batch, line));
        assertDoesNotThrow(() -> service.requireCleared(other, line));
    }

    @ParameterizedTest
    @EnumSource(value = BatchStatus.class, names = {"RELEASED", "HOLD", "REJECTED"})
    void aClosedBatchCannotGoOnTheLine(BatchStatus status) {
        decide(perform(batch).id(), Decision.APPROVE);
        batch.setBatchStatus(status);
        assertRefused(409, () -> service.requireCleared(batch, line));
        assertRefused(409, () -> perform(batch));
    }

    @Test
    void theLineMustBeCleanWhenItIsClearedAndStillCleanWhenItIsApproved() {
        when(cleaning.requireReady(batch, line)).thenThrow(com.pharmapack.qms.common.Checks.conflict("not clean"));
        assertThrows(ResponseStatusException.class, () -> perform(batch));
        assertTrue(stored.isEmpty());

        reset(cleaning);
        Long id = perform(batch).id();
        when(cleaning.requireReady(batch, line)).thenThrow(com.pharmapack.qms.common.Checks.conflict("too old"));
        assertThrows(ResponseStatusException.class, () -> decide(id, Decision.APPROVE));
        assertEquals(ClearanceStatus.PENDING, stored.getFirst().getStatus());
    }
}
