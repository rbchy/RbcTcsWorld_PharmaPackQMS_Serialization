package com.pharmapack.qms.demo;

import com.pharmapack.qms.aql.*;
import com.pharmapack.qms.master.*;
import com.pharmapack.qms.product.*;
import com.pharmapack.qms.supplier.*;
import com.pharmapack.qms.workforce.*;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Product, line, materials and crew of the demo. All have a DEMO code, so a demo never uses real stock or a real line. */
@Component
class DemoMasterData {

    private final ProductRepository products;
    private final LineRepository lines;
    private final MaterialRepository materials;
    private final SupplierRepository suppliers;
    private final AqlPlanRepository aqlPlans;
    private final EmployeeRepository employees;
    private final CrewAssignmentRepository crew;

    DemoMasterData(ProductRepository products, LineRepository lines, MaterialRepository materials, SupplierRepository suppliers,
                   AqlPlanRepository aqlPlans, EmployeeRepository employees, CrewAssignmentRepository crew) {
        this.products = products;
        this.lines = lines;
        this.materials = materials;
        this.suppliers = suppliers;
        this.aqlPlans = aqlPlans;
        this.employees = employees;
        this.crew = crew;
    }

    Product product() {
        Product p = products.findByProductCode("DEMO-TAB").orElseGet(() -> Product.builder().productCode("DEMO-TAB")
                .productName("Demo Tablets (training data)").strength("10 mg").dosageForm("Tablet").packSize("4 blisters").build());
        if (p.getOeb() == null) p.setOeb(2);
        return products.save(p);
    }

    PackagingLine line() {
        return lines.findAll().stream().filter(l -> "DEMO-LINE".equals(l.getLineCode())).findFirst().orElseGet(() -> {
            PackagingLine l = new PackagingLine();
            l.setLineCode("DEMO-LINE");
            l.setLineName("Demo Line (training data)");
            l.setLocation("Demo");
            return lines.save(l);
        });
    }

    Material material(String code, String name, String uom) {
        return materials.findAll().stream().filter(m -> code.equals(m.getMaterialCode())).findFirst().orElseGet(() -> {
            Material m = new Material();
            m.setMaterialCode(code);
            m.setMaterialName(name);
            m.setMaterialType("PACKAGING");
            m.setUom(uom);
            return materials.save(m);
        });
    }

    Supplier supplier() {
        return suppliers.findAll().stream().filter(s -> "DEMO-SUP".equals(s.getSupplierCode())).findFirst()
                .orElseGet(() -> suppliers.save(Supplier.builder().supplierCode("DEMO-SUP").supplierName("Demo Supplier (training data)").build()));
    }

    AqlPlan aqlPlan() {
        return aqlPlans.findAll().stream().filter(p -> "DEMO-AQL".equals(p.getPlanCode())).findFirst().orElseGet(() -> {
            AqlPlan p = new AqlPlan();
            p.setPlanCode("DEMO-AQL");
            p.setInspectionLevel("II");
            p.setAqlValue(new BigDecimal("1.0"));
            p.setSampleSize(125);
            p.setAcceptanceNumber(3);
            p.setRejectionNumber(4);
            p.setDescription("Plan of the demo batch");
            return aqlPlans.save(p);
        });
    }

    /** People who have no place yet on that day: nobody can stand on two batches at once, so a second demo gets a new crew. */
    List<Employee> freeCrew(int size, LocalDate day) {
        List<Employee> free = new ArrayList<>();
        for (int i = 1; free.size() < size; i++) {
            String code = "DEMO-E%02d".formatted(i);
            Employee e = employees.findByEmployeeCode(code).orElse(null);
            if (e == null) e = employees.save(Employee.builder().employeeCode(code).fullName("Demo Colleague " + i).jobRole("Packaging Operator").build());
            if ("ACTIVE".equals(e.getStatus()) && crew.findByEmployeeIdAndWorkDate(e.getId(), day).isEmpty()) free.add(e);
        }
        return free;
    }
}
