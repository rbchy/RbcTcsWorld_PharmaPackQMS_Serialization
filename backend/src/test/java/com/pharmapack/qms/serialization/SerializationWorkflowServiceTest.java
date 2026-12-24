package com.pharmapack.qms.serialization;

import com.pharmapack.qms.batch.Batch;
import com.pharmapack.qms.line.LineSimulatorService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** CREATED, PRINTED, VISION_VERIFIED, COMMISSIONED: no step can be skipped, and all of them need a running line. */
class SerializationWorkflowServiceTest {

    private static final String SERIAL = "SN-1", LOT = "B-1", EXPIRY = "2028-09-01";

    private final SerializedUnitRepository units = mock(SerializedUnitRepository.class);
    private final SerializationEventRepository events = mock(SerializationEventRepository.class);
    private final VisionResultRepository vision = mock(VisionResultRepository.class);
    private final LineSimulatorService line = new LineSimulatorService();
    private final SerializationWorkflowService service = new SerializationWorkflowService(units, events, vision, line);

    private final Batch batch = Batch.builder().id(1L).batchNumber(LOT).expiryDate(LocalDate.parse(EXPIRY)).build();
    private final SerializedUnit unit = SerializedUnit.builder().id(1L).batch(batch).serialNumber(SERIAL).status("CREATED").build();
    private final List<SerializationEvent> logged = new ArrayList<>();

    @BeforeEach
    void setUp() {
        line.start();
        when(units.findBySerialNumber(SERIAL)).thenReturn(Optional.of(unit));
        when(vision.save(any())).thenAnswer(i -> i.getArgument(0));
        when(events.save(any())).thenAnswer(i -> { logged.add(i.getArgument(0)); return i.getArgument(0); });
    }

    private void refused(org.junit.jupiter.api.function.Executable step) { assertThrows(IllegalArgumentException.class, step); }

    @Test
    void aGoodUnitPassesEveryStepAndLeavesATrace() {
        service.print(SERIAL);
        assertEquals("PRINTED", unit.getStatus());
        assertEquals(VisionDecision.PASS, service.verify(SERIAL, SERIAL, LOT, EXPIRY).getDecision());
        assertEquals("VISION_VERIFIED", unit.getStatus());
        service.commission(SERIAL);
        assertEquals("COMMISSIONED", unit.getStatus());
        assertNotNull(unit.getCommissionedAt());
        assertEquals(List.of(SerializationEventType.PRINTED, SerializationEventType.VISION_VERIFIED, SerializationEventType.COMMISSIONED),
                logged.stream().map(SerializationEvent::getEventType).toList());
    }

    @ParameterizedTest(name = "barcode {0}, lot {1}, expiry {2}")
    @CsvSource({"SN-2, B-1, 2028-09-01", "SN-1, B-2, 2028-09-01", "SN-1, B-1, 2029-09-01"})
    void oneWrongPrintRejectsTheUnitForGood(String barcode, String lot, String expiry) {
        service.print(SERIAL);
        assertEquals(VisionDecision.FAIL, service.verify(SERIAL, barcode, lot, expiry).getDecision());
        assertEquals("REJECTED", unit.getStatus());
        refused(() -> service.commission(SERIAL));
        refused(() -> service.verify(SERIAL, SERIAL, LOT, EXPIRY));
    }

    @Test
    void aBatchWithoutExpiryExpectsNonePrinted() {
        batch.setExpiryDate(null);
        service.print(SERIAL);
        assertEquals(VisionDecision.PASS, service.verify(SERIAL, SERIAL, LOT, null).getDecision());
    }

    @Test
    void noStepCanBeSkippedOrRepeated() {
        refused(() -> service.verify(SERIAL, SERIAL, LOT, EXPIRY));
        refused(() -> service.commission(SERIAL));
        service.print(SERIAL);
        refused(() -> service.print(SERIAL));
        refused(() -> service.commission(SERIAL));
        assertEquals("PRINTED", unit.getStatus());
    }

    @Test
    void nothingHappensWhileTheLineStands() {
        line.stop();
        assertEquals(409, assertThrows(ResponseStatusException.class, () -> service.print(SERIAL)).getStatusCode().value());
        unit.setStatus("PRINTED");
        assertThrows(ResponseStatusException.class, () -> service.verify(SERIAL, SERIAL, LOT, EXPIRY));
        unit.setStatus("VISION_VERIFIED");
        assertThrows(ResponseStatusException.class, () -> service.commission(SERIAL));
        assertTrue(logged.isEmpty());
    }

    @Test
    void decommissioningNeedsAReasonAndWorksOnce() {
        refused(() -> service.decommission(SERIAL, null, "damaged"));
        assertEquals("CREATED", unit.getStatus());
        service.decommission(SERIAL, DecommissionReason.DAMAGED_PACKAGE, "Crushed");
        assertEquals("DECOMMISSIONED", unit.getStatus());
        assertEquals("DAMAGED_PACKAGE", logged.getFirst().getReasonCode());
        refused(() -> service.decommission(SERIAL, DecommissionReason.OTHER, "again"));
        assertEquals(1, logged.size());
    }

    @Test
    void aShippedUnitStaysShipped() {
        unit.setStatus("SHIPPED");
        refused(() -> service.decommission(SERIAL, DecommissionReason.OTHER, null));
        assertEquals("SHIPPED", unit.getStatus());
    }

    @Test
    void anUnknownSerialIsRefusedEverywhere() {
        refused(() -> service.print("SN-9"));
        refused(() -> service.verify("SN-9", "SN-9", LOT, EXPIRY));
        refused(() -> service.commission("SN-9"));
        refused(() -> service.decommission("SN-9", DecommissionReason.OTHER, null));
    }
}
