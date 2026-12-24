package com.pharmapack.qms.master;

import com.pharmapack.qms.audit.AuditTrailService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Master data is only added: an id in the request must not replace what is there. */
class MasterControllerTest {

    private final MaterialRepository materials = mock(MaterialRepository.class);
    private final EquipmentRepository equipment = mock(EquipmentRepository.class);
    private final LineRepository lines = mock(LineRepository.class);
    private final AuditTrailService audit = mock(AuditTrailService.class);
    private final MasterController controller = new MasterController(materials, equipment, lines, audit);

    @Test
    void newRecordsAlwaysGetTheirOwnId() {
        when(materials.save(any())).thenAnswer(i -> i.getArgument(0));
        when(equipment.save(any())).thenAnswer(i -> i.getArgument(0));
        when(lines.save(any())).thenAnswer(i -> i.getArgument(0));
        Material m = new Material();
        m.setId(1L);
        m.setMaterialCode("M-9");
        Equipment e = new Equipment();
        e.setId(1L);
        PackagingLine l = new PackagingLine();
        l.setId(1L);

        assertNull(controller.material(m).getId());
        assertNull(controller.equipment(e).getId());
        assertNull(controller.line(l).getId());
        verify(audit).log("CREATE", "Material", null, "code", null, "M-9");
    }
}
