package com.pharmapack.qms.production;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.clearance.LineClearanceService;
import com.pharmapack.qms.common.Checks;
import com.pharmapack.qms.master.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ProductionControllerTest {

    @Test
    void noRunIsSavedWhenTheLineIsNotCleared() {
        ProductionRunRepository runs = mock(ProductionRunRepository.class);
        BatchRepository batches = mock(BatchRepository.class);
        LineRepository lines = mock(LineRepository.class);
        LineClearanceService clearance = mock(LineClearanceService.class);
        Batch batch = Batch.builder().id(1L).batchNumber("B-1").build();
        PackagingLine line = new PackagingLine();
        when(batches.findById(1L)).thenReturn(Optional.of(batch));
        when(lines.findById(2L)).thenReturn(Optional.of(line));
        doThrow(Checks.conflict("not cleared")).when(clearance).requireCleared(batch, line);

        var controller = new ProductionController(runs, mock(ProductionEntryRepository.class), batches, lines,
                mock(EquipmentRepository.class), mock(AuditTrailService.class), clearance);
        assertThrows(ResponseStatusException.class, () -> controller.run(new ProductionController.RunCreate(1L, 2L, null)));
        verify(runs, never()).save(any());
    }
}
