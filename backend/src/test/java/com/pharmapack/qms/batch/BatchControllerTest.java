package com.pharmapack.qms.batch;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BatchControllerTest {

    private final BatchService service = mock(BatchService.class);
    private final BatchController controller = new BatchController(service);

    @Test
    void releaseCannotBypassTheBatchRecord() {
        var e = assertThrows(ResponseStatusException.class, () -> controller.status(1L, new BatchController.Status("RELEASED")));
        assertEquals(409, e.getStatusCode().value());
        verifyNoInteractions(service);
    }

    @Test
    void anUnknownStatusIsRefusedAndAKnownOneIsApplied() {
        assertThrows(IllegalArgumentException.class, () -> controller.status(1L, new BatchController.Status("FLYING")));
        assertThrows(IllegalArgumentException.class, () -> controller.status(1L, new BatchController.Status(null)));
        controller.status(1L, new BatchController.Status("QA_REVIEW"));
        verify(service).status(1L, BatchStatus.QA_REVIEW);
    }
}
