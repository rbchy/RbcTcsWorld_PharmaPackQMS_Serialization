package com.pharmapack.qms.master;

import com.pharmapack.qms.audit.AuditTrailService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/master")
public class MasterController {

    private final MaterialRepository materialRepository;
    private final EquipmentRepository equipmentRepository;
    private final LineRepository lineRepository;
    private final AuditTrailService audit;

    public MasterController(
            MaterialRepository materialRepository,
            EquipmentRepository equipmentRepository,
            LineRepository lineRepository,
            AuditTrailService audit) {

        this.materialRepository = materialRepository;
        this.equipmentRepository = equipmentRepository;
        this.lineRepository = lineRepository;
        this.audit = audit;
    }

    // =========================
    // MATERIAL
    // =========================

    @GetMapping("/materials")
    public List<Material> materials() {
        return materialRepository.findAll();
    }

    @PostMapping("/materials")
    @ResponseStatus(HttpStatus.CREATED)
    public Material material(@RequestBody Material material) {
        material.setId(null);   // always a new record: an id in the request would overwrite an existing one
        Material saved = materialRepository.save(material);
        audit.log("CREATE", "Material", saved.getId(), "code", null, saved.getMaterialCode());
        return saved;
    }

    // =========================
    // EQUIPMENT
    // =========================

    @GetMapping("/equipment")
    public List<Equipment> equipment() {
        return equipmentRepository.findAll();
    }

    @PostMapping("/equipment")
    @ResponseStatus(HttpStatus.CREATED)
    public Equipment equipment(@RequestBody Equipment equipment) {
        equipment.setId(null);   // always a new record: an id in the request would overwrite an existing one
        Equipment saved = equipmentRepository.save(equipment);
        audit.log("CREATE", "Equipment", saved.getId(), "code", null, saved.getEquipmentCode());
        return saved;
    }

    // =========================
    // PACKAGING LINES
    // =========================

    @GetMapping("/lines")
    public List<PackagingLine> lines() {
        return lineRepository.findAll();
    }

    @PostMapping("/lines")
    @ResponseStatus(HttpStatus.CREATED)
    public PackagingLine line(@RequestBody PackagingLine line) {
        line.setId(null);   // always a new record: an id in the request would overwrite an existing one
        PackagingLine saved = lineRepository.save(line);
        audit.log("CREATE", "PackagingLine", saved.getId(), "code", null, saved.getLineCode());
        return saved;
    }
}
