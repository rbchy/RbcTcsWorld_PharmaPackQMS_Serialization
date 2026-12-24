package com.pharmapack.qms.cleaning;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.batch.Batch;
import com.pharmapack.qms.cleaning.CleaningService.*;
import com.pharmapack.qms.esignature.SignatureService;
import com.pharmapack.qms.master.*;
import com.pharmapack.qms.product.*;
import com.pharmapack.qms.production.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.function.Executable;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CleaningServiceTest {

    private final LineCleaningRepository cleanings = mock(LineCleaningRepository.class);
    private final LineRepository lines = mock(LineRepository.class);
    private final ProductionRunRepository runs = mock(ProductionRunRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final SignatureService signatures = mock(SignatureService.class);
    private final CleaningService service = new CleaningService(cleanings, lines, mock(EquipmentRepository.class), runs, users, signatures, mock(AuditTrailService.class), 72);

    private final User operator = User.builder().id(1L).username("operator").fullName("Operator").build();
    private final User lead = User.builder().id(2L).username("lead").fullName("Lead").build();
    private final Product mild = Product.builder().id(10L).productCode("MILD").oeb(2).build();
    private final Product potent = Product.builder().id(11L).productCode("POTENT").oeb(4).build();
    private final PackagingLine line = new PackagingLine();
    private LineCleaning latest;

    @BeforeEach
    void setUp() {
        line.setId(3L);
        line.setLineCode("LINE-03");
        when(lines.findForUpdate(3L)).thenReturn(Optional.of(line));
        when(users.findById(1L)).thenReturn(Optional.of(operator));
        when(users.findById(2L)).thenReturn(Optional.of(lead));
        when(cleanings.save(any())).thenAnswer(i -> { latest = i.getArgument(0); latest.setId(5L); return latest; });
        when(cleanings.findById(5L)).thenAnswer(i -> Optional.ofNullable(latest));
        when(cleanings.findFirstByLineIdAndEquipmentIsNullOrderByIdDesc(3L)).thenAnswer(i -> Optional.ofNullable(latest));
        TestLogin.as(operator, "OPERATOR");
    }

    @AfterEach
    void tearDown() { TestLogin.clear(); }

    private static Batch batch(Product p) { return Batch.builder().id(7L).batchNumber("B-" + p.getProductCode()).product(p).build(); }

    private void lastRun(long id, Product p) {
        when(runs.findFirstByLineIdOrderByIdDesc(3L)).thenReturn(Optional.of(ProductionRun.builder().id(id).batch(batch(p)).line(line).status("COMPLETED").build()));
    }

    private void clean(CleaningType type) {
        TestLogin.as(operator, "OPERATOR");
        service.record(new Clean(3L, null, type, "Wiped", null));
    }

    private void verified(CleaningType type) {
        clean(type);
        TestLogin.as(lead, "QA");
        service.verify(5L, new Verify(Decision.VERIFY, "Clean"));
    }

    private static void refused(int code, String text, Executable call) {
        var e = assertThrows(ResponseStatusException.class, call);
        assertEquals(code, e.getStatusCode().value());
        assertTrue(e.getReason().contains(text), e.getReason());
    }

    @Test
    void aLineNeedsAVerifiedCleaning() {
        refused(409, "no cleaning record", () -> service.requireReady(batch(mild), line));
        clean(CleaningType.MAJOR);
        refused(409, "second person", () -> service.requireReady(batch(mild), line));
        TestLogin.as(lead, "SUPERVISOR");
        service.verify(5L, new Verify(Decision.VERIFY, "Clean"));
        assertSame(latest, service.requireReady(batch(mild), line));
        verify(signatures).sign("LineCleaning", 5L, "VERIFY", "Clean");
    }

    @Test
    void aRejectedCleaningDoesNotCount() {
        clean(CleaningType.MAJOR);
        TestLogin.as(lead, "SUPERVISOR");
        service.verify(5L, new Verify(Decision.REJECT, "Dust under the belt"));
        refused(409, "rejected", () -> service.requireReady(batch(mild), line));
        refused(409, "already", () -> service.verify(5L, new Verify(Decision.VERIFY, "Second thoughts")));
    }

    @Test
    void nobodyChecksTheirOwnCleaning() {
        clean(CleaningType.MAJOR);
        TestLogin.as(operator, "SUPERVISOR");
        refused(409, "yourself", () -> service.verify(5L, new Verify(Decision.VERIFY, "Clean")));
    }

    @Test
    void anotherRunEndsTheCleaning() {
        lastRun(20L, mild);
        verified(CleaningType.MINOR);
        assertNotNull(service.requireReady(batch(mild), line));
        lastRun(21L, mild);
        refused(409, "since its last cleaning", () -> service.requireReady(batch(mild), line));
    }

    @Test
    void aProductChangeNeedsAMajorCleaning() {
        lastRun(20L, mild);
        verified(CleaningType.MINOR);
        Product other = Product.builder().id(12L).productCode("OTHER").oeb(1).build();
        refused(409, "MAJOR", () -> service.requireReady(batch(other), line));
        verified(CleaningType.MAJOR);
        assertNotNull(service.requireReady(batch(other), line));
    }

    @Test
    void afterAPotentProductOnlyQaChecksTheCleaning() {
        lastRun(20L, potent);
        clean(CleaningType.MAJOR);
        TestLogin.as(lead, "SUPERVISOR");
        refused(403, "OEB 4", () -> service.verify(5L, new Verify(Decision.VERIFY, "Clean")));
        TestLogin.as(lead, "QA");
        assertEquals(CleaningStatus.VERIFIED, service.verify(5L, new Verify(Decision.VERIFY, "Clean")).status());
    }

    @Test
    void anOldCleaningHasExpired() {
        verified(CleaningType.MAJOR);
        latest.setCleanedAt(LocalDateTime.now().minusHours(73));
        refused(409, "older than 72 hours", () -> service.requireReady(batch(mild), line));
    }

    @Test
    void theLineMustBeBuiltForTheClassOfTheProduct() {
        verified(CleaningType.MAJOR);
        refused(409, "approved up to OEB 2", () -> service.requireReady(batch(potent), line));
        line.setMaxOeb(4);
        assertNotNull(service.requireReady(batch(potent), line));
        Product unknown = Product.builder().id(13L).productCode("NEW").build();
        refused(409, "no OEB class", () -> service.requireReady(batch(unknown), line));
    }

    @Test
    void aRunningLineIsNotCleaned() {
        when(runs.findFirstByLineIdAndStatus(3L, "IN_PROGRESS")).thenReturn(Optional.of(ProductionRun.builder().id(9L).batch(batch(mild)).line(line).build()));
        refused(409, "still running", () -> clean(CleaningType.MINOR));
    }
}
