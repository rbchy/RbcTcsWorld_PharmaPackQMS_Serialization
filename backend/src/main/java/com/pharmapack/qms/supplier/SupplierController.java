package com.pharmapack.qms.supplier;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static com.pharmapack.qms.common.Checks.required;

@RestController
@RequestMapping("/api/suppliers")
public class SupplierController {

    private final SupplierRepository suppliers;
    private final AuditTrailService audit;

    public SupplierController(SupplierRepository suppliers, AuditTrailService audit) {
        this.suppliers = suppliers;
        this.audit = audit;
    }

    public record Create(String supplierCode, String supplierName, String contactEmail) {}
    public record Qualification(SupplierQualification status) {}

    @GetMapping
    public List<Supplier> list() { return suppliers.findAll(); }

    /** A new supplier starts as CONDITIONAL; only QA can approve or suspend it. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Supplier create(@RequestBody Create x) {
        required(x.supplierCode(), "supplierCode");
        required(x.supplierName(), "supplierName");
        if (suppliers.existsBySupplierCode(x.supplierCode())) throw new IllegalArgumentException("Duplicate supplier code");
        Supplier s = suppliers.save(Supplier.builder().supplierCode(x.supplierCode()).supplierName(x.supplierName())
                .contactEmail(x.contactEmail()).qualificationStatus(SupplierQualification.CONDITIONAL).build());
        audit.log("CREATE", "Supplier", s.getId(), "supplierCode", null, s.getSupplierCode());
        return s;
    }

    @PatchMapping("/{id}/qualification")
    @Transactional
    public Supplier qualify(@PathVariable Long id, @RequestBody Qualification x) {
        CurrentUser.requireAnyRole("QA", "ADMIN");
        SupplierQualification status = required(x.status(), "status");
        Supplier s = suppliers.findById(id).orElseThrow(() -> new IllegalArgumentException("Supplier not found: " + id));
        SupplierQualification old = s.getQualificationStatus();
        s.setQualificationStatus(status);
        audit.log("STATUS_CHANGE", "Supplier", id, "qualificationStatus", old, status);
        return suppliers.save(s);
    }
}
