package com.pharmapack.qms.batch;

import com.pharmapack.qms.closing.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BatchControllerTest {

    private final BatchService service = mock(BatchService.class);
    private final LotClosingRepository closings = mock(LotClosingRepository.class);
    private final BatchController controller = new BatchController(service, closings);

    @Test
    void releaseCannotBypassTheBatchRecord() {
        var e = assertThrows(ResponseStatusException.class, () -> controller.status(1L, new BatchController.Status("RELEASED")));
        assertEquals(409, e.getStatusCode().value());
        verifyNoInteractions(service);
    }

    @Test
    void packagingIsCompletedAndReopenedOnlyThroughLotClosing() {
        assertThrows(ResponseStatusException.class, () -> controller.status(1L, new BatchController.Status("PACKAGING_COMPLETED")));
        when(closings.existsByBatchIdAndStatus(1L, LotClosing.CLOSED)).thenReturn(true);
        assertThrows(ResponseStatusException.class, () -> controller.status(1L, new BatchController.Status("PACKAGING_IN_PROGRESS")));
        verifyNoInteractions(service);
        controller.status(1L, new BatchController.Status("HOLD"));
        verify(service).changeByHand(1L, BatchStatus.HOLD);
    }

    @Test
    void anUnknownStatusIsRefusedAndAKnownOneIsApplied() {
        assertThrows(IllegalArgumentException.class, () -> controller.status(1L, new BatchController.Status("FLYING")));
        assertThrows(IllegalArgumentException.class, () -> controller.status(1L, new BatchController.Status(null)));
        controller.status(1L, new BatchController.Status("QA_REVIEW"));
        verify(service).changeByHand(1L, BatchStatus.QA_REVIEW);
    }
}
