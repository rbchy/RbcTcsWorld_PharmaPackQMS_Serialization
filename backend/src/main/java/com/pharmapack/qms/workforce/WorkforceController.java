package com.pharmapack.qms.workforce;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.batch.BatchRepository;
import com.pharmapack.qms.master.LineRepository;
import com.pharmapack.qms.training.TrainingService;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

import static com.pharmapack.qms.common.Checks.conflict;
import static com.pharmapack.qms.common.Checks.required;

/** Employees, shifts, crew placement per batch, and overtime. */
@RestController
@RequestMapping("/api/workforce")
public class WorkforceController {

    static final int MAX_OVERTIME_MINUTES = 480;

    private final EmployeeRepository employees;
    private final ShiftRepository shifts;
    private final CrewAssignmentRepository crew;
    private final BatchRepository batches;
    private final LineRepository lines;
    private final TrainingService training;
    private final AuditTrailService audit;

    public WorkforceController(EmployeeRepository employees, ShiftRepository shifts, CrewAssignmentRepository crew,
                               BatchRepository batches, LineRepository lines, TrainingService training, AuditTrailService audit) {
        this.employees = employees;
        this.shifts = shifts;
        this.crew = crew;
        this.batches = batches;
        this.lines = lines;
        this.training = training;
        this.audit = audit;
    }

    public record NewEmployee(String employeeCode, String fullName, String jobRole) {}
    public record Assign(Long batchId, Long lineId, Long shiftId, Long employeeId, LocalDate workDate, String duty, Integer overtimeMinutes) {}

    @GetMapping("/employees")
    public List<Employee> employees() { return employees.findAll(); }

    @PostMapping("/employees")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Employee addEmployee(@RequestBody NewEmployee x) {
        required(x.employeeCode(), "employeeCode");
        required(x.fullName(), "fullName");
        required(x.jobRole(), "jobRole");
        if (employees.existsByEmployeeCode(x.employeeCode())) throw new IllegalArgumentException("Duplicate employee code");
        Employee e = employees.save(Employee.builder().employeeCode(x.employeeCode()).fullName(x.fullName()).jobRole(x.jobRole()).build());
        audit.log("CREATE", "Employee", e.getId(), "employeeCode", null, e.getEmployeeCode());
        return e;
    }

    @GetMapping("/shifts")
    public List<Shift> shifts() { return shifts.findAll(); }

    @GetMapping("/assignments")
    @Transactional(readOnly = true)
    public List<CrewAssignmentResponse> assignments(@RequestParam(required = false) Long batchId) {
        var rows = batchId == null ? crew.findAllByOrderByIdDesc() : crew.findByBatchIdOrderByIdAsc(batchId);
        return rows.stream().map(CrewAssignmentResponse::from).toList();
    }

    @PostMapping("/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public CrewAssignmentResponse assign(@RequestBody Assign x) {
        LocalDate day = required(x.workDate(), "workDate");
        required(x.duty(), "duty");
        int overtime = x.overtimeMinutes() == null ? 0 : x.overtimeMinutes();
        if (overtime < 0 || overtime > MAX_OVERTIME_MINUTES) {
            throw new IllegalArgumentException("overtimeMinutes must be between 0 and " + MAX_OVERTIME_MINUTES);
        }
        var batch = batches.findById(required(x.batchId(), "batchId")).orElseThrow(() -> new IllegalArgumentException("Batch not found"));
        var line = lines.findById(required(x.lineId(), "lineId")).orElseThrow(() -> new IllegalArgumentException("Packaging line not found"));
        var shift = shifts.findById(required(x.shiftId(), "shiftId")).orElseThrow(() -> new IllegalArgumentException("Shift not found"));
        var employee = employees.findById(required(x.employeeId(), "employeeId")).orElseThrow(() -> new IllegalArgumentException("Employee not found"));
        if (!"ACTIVE".equals(employee.getStatus())) throw conflict("Employee " + employee.getEmployeeCode() + " is not ACTIVE");
        training.requireTrained(employee, batch.getProduct().requireOeb(), day);
        // One person cannot be in two places: one placement per employee, shift and day.
        boolean placed = crew.findByEmployeeIdAndWorkDate(employee.getId(), day).stream()
                .anyMatch(c -> c.getShift().getId().equals(shift.getId()));
        if (placed) throw conflict(employee.getEmployeeCode() + " is already placed in shift " + shift.getShiftCode() + " on " + day);

        CrewAssignment saved = crew.save(CrewAssignment.builder().batch(batch).line(line).shift(shift).employee(employee)
                .workDate(day).duty(x.duty()).overtimeMinutes(overtime).build());
        audit.log("CREATE", "CrewAssignment", saved.getId(), "employee", null, employee.getEmployeeCode());
        return CrewAssignmentResponse.from(saved);
    }
}
