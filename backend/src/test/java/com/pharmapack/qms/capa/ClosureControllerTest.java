package com.pharmapack.qms.capa;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.TestLogin;
import com.pharmapack.qms.deviation.*;
import com.pharmapack.qms.esignature.SignatureService;
import org.junit.jupiter.api.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClosureControllerTest {

    private final DeviationRepository deviations = mock(DeviationRepository.class);
    private final CapaRepository capas = mock(CapaRepository.class);
    private final SignatureService signatures = mock(SignatureService.class);
    private final ClosureController controller = new ClosureController(deviations, capas, mock(AuditTrailService.class), signatures);
    private final Deviation deviation = new Deviation();

    @BeforeEach
    void setUp() {
        TestLogin.as("QA");
        deviation.setId(3L);
        when(deviations.findById(3L)).thenReturn(Optional.of(deviation));
    }

    @AfterEach
    void tearDown() { TestLogin.clear(); }

    private int refusal() {
        return assertThrows(ResponseStatusException.class,
                () -> controller.closeDeviation(3L, new ClosureController.CloseDeviation("Root cause fixed"))).getStatusCode().value();
    }

    @Test
    void aDeviationWithAnOpenCapaCannotBeClosed() {
        when(capas.countByDeviationIdAndStatusNot(3L, "CLOSED")).thenReturn(1L);
        assertEquals(409, refusal());
        assertEquals("OPEN", deviation.getStatus());
    }

    @Test
    void closingIsSignedAndHappensOnce() {
        assertEquals("CLOSED", controller.closeDeviation(3L, new ClosureController.CloseDeviation("Root cause fixed")).status());
        assertNotNull(deviation.getClosedAt());
        verify(signatures).sign("Deviation", 3L, "CLOSE", "Root cause fixed");
        assertEquals(409, refusal());
    }

    @Test
    void anOperatorCannotCloseADeviation() {
        TestLogin.as("OPERATOR");
        assertEquals(403, refusal());
    }
}
