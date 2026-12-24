package com.pharmapack.qms.training;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.esignature.SignatureService;
import com.pharmapack.qms.workforce.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.util.*;

import static com.pharmapack.qms.common.Checks.*;

/** Who is trained for what, and until when. Nobody is placed on a line without every training that its product needs. */
@Service
public class TrainingService {

    static final int EXPIRING_DAYS = 30;

    private final TrainingCourseRepository courses;
    private final TrainingSessionRepository sessions;
    private final TrainingRecordRepository records;
    private final EmployeeRepository employees;
    private final UserRepository users;
    private final SignatureService signatures;
    private final AuditTrailService audit;

    public TrainingService(TrainingCourseRepository courses, TrainingSessionRepository sessions, TrainingRecordRepository records,
                           EmployeeRepository employees, UserRepository users, SignatureService signatures, AuditTrailService audit) {
        this.courses = courses;
        this.sessions = sessions;
        this.records = records;
        this.employees = employees;
        this.users = users;
        this.signatures = signatures;
        this.audit = audit;
    }

    public record NewCourse(String courseCode, String courseName, Integer validMonths, Integer minOeb) {}
    public record CourseStatus(String status, String reason) {}
    public record Train(Long courseId, LocalDate trainedOn, Boolean passed, List<Long> employeeIds, String remarks) {}

    public enum State { VALID, EXPIRING, EXPIRED, FAILED, MISSING }
    public record Cell(Long courseId, State state, LocalDate trainedOn, LocalDate expiresOn) {}
    /** upToOeb: the highest class this person may work with today; 0: may not stand on a line. */
    public record Row(Long employeeId, String employeeCode, String fullName, String jobRole, int upToOeb, List<Cell> cells) {}
    public record Matrix(List<TrainingCourse> courses, List<Row> employees) {}
    public record SessionResponse(Long id, String courseCode, LocalDate trainedOn, LocalDate expiresOn, boolean passed, String trainer, int employees) {}
    public record History(Long id, String employeeCode, String fullName, String courseCode, LocalDate trainedOn, LocalDate expiresOn, String result, String trainer, String remarks) {}

    @Transactional(readOnly = true)
    public List<TrainingCourse> courses() { return courses.findAll(); }

    @Transactional
    public TrainingCourse addCourse(NewCourse x) {
        CurrentUser.requireAnyRole("QA", "ADMIN");
        required(x.courseCode(), "courseCode");
        required(x.courseName(), "courseName");
        int months = required(x.validMonths(), "validMonths");
        if (months < 1 || months > 60) throw new IllegalArgumentException("validMonths must be between 1 and 60");
        if (x.minOeb() != null && (x.minOeb() < 1 || x.minOeb() > 5)) throw new IllegalArgumentException("minOeb must be between 1 and 5");
        if (courses.existsByCourseCode(x.courseCode())) throw new IllegalArgumentException("Duplicate course code");
        TrainingCourse c = courses.save(TrainingCourse.builder().courseCode(x.courseCode()).courseName(x.courseName()).validMonths(months).minOeb(x.minOeb())
                .status(TrainingCourse.ACTIVE).build());
        audit.log("CREATE", "TrainingCourse", c.getId(), "courseCode", null, c.getCourseCode());
        return c;
    }

    /** An inactive course is no longer asked for; its records stay. */
    @Transactional
    public TrainingCourse changeCourse(Long id, CourseStatus x) {
        CurrentUser.requireAnyRole("QA", "ADMIN");
        String status = oneOf(x.status(), "status", TrainingCourse.ACTIVE, TrainingCourse.INACTIVE);
        required(x.reason(), "reason");
        TrainingCourse c = courses.findById(id).orElseThrow(() -> new IllegalArgumentException("Course not found: " + id));
        if (status.equals(c.getStatus())) throw conflict("This course is already " + status);
        String old = c.getStatus();
        c.setStatus(status);
        courses.save(c);
        signatures.sign("TrainingCourse", id, status, x.reason());
        audit.log("STATUS_CHANGE", "TrainingCourse", id, "status", old, status + ": " + x.reason());
        return c;
    }

    /** The trainer is the person who is logged in, and signs once for the group. */
    @Transactional
    public SessionResponse train(Train x) {
        CurrentUser.requireAnyRole("SUPERVISOR", "QA", "ADMIN");
        TrainingCourse course = courses.findById(required(x.courseId(), "courseId")).orElseThrow(() -> new IllegalArgumentException("Course not found"));
        if (!TrainingCourse.ACTIVE.equals(course.getStatus())) throw conflict("Course " + course.getCourseCode() + " is not active");
        LocalDate day = required(x.trainedOn(), "trainedOn");
        if (day.isAfter(LocalDate.now())) throw new IllegalArgumentException("trainedOn must not be in the future");
        boolean passed = required(x.passed(), "passed");
        if (!passed && (x.remarks() == null || x.remarks().isBlank())) throw new IllegalArgumentException("Remarks are required when the training was not passed");
        if (x.employeeIds() == null || x.employeeIds().isEmpty()) throw new IllegalArgumentException("Choose at least one employee");
        List<Employee> group = employees.findAllById(new LinkedHashSet<>(x.employeeIds()));
        if (group.size() != new HashSet<>(x.employeeIds()).size()) throw new IllegalArgumentException("Employee not found");
        group.stream().filter(e -> !"ACTIVE".equals(e.getStatus())).findFirst().ifPresent(e -> { throw conflict("Employee " + e.getEmployeeCode() + " is not ACTIVE"); });
        Long me = CurrentUser.id();
        if (me == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        User trainer = users.findById(me).orElseThrow(() -> new IllegalArgumentException("User not found"));

        TrainingSession s = sessions.save(TrainingSession.builder().course(course).trainedOn(day).expiresOn(day.plusMonths(course.getValidMonths())).passed(passed)
                .remarks(x.remarks()).trainer(trainer).createdAt(LocalDateTime.now()).build());
        records.saveAll(group.stream().map(e -> TrainingRecord.builder().session(s).employee(e).build()).toList());
        signatures.sign("TrainingSession", s.getId(), passed ? "TRAINED" : "NOT_PASSED", course.getCourseCode() + ", " + group.size() + " employee(s)");
        audit.log("CREATE", "TrainingSession", s.getId(), course.getCourseCode(), null,
                (passed ? "Passed: " : "Not passed: ") + String.join(", ", group.stream().map(Employee::getEmployeeCode).toList()));
        return new SessionResponse(s.getId(), course.getCourseCode(), day, s.getExpiresOn(), passed, trainer.getFullName(), group.size());
    }

    @Transactional(readOnly = true)
    public List<History> history() {
        return records.findAllInOrder().reversed().stream().limit(200).map(r -> {
            var s = r.getSession();
            return new History(r.getId(), r.getEmployee().getEmployeeCode(), r.getEmployee().getFullName(), s.getCourse().getCourseCode(), s.getTrainedOn(), s.getExpiresOn(),
                    s.isPassed() ? "PASS" : "FAIL", s.getTrainer().getFullName(), s.getRemarks());
        }).toList();
    }

    @Transactional(readOnly = true)
    public Matrix matrix() {
        LocalDate today = LocalDate.now();
        List<TrainingCourse> active = courses.findByStatusOrderByIdAsc(TrainingCourse.ACTIVE);
        Map<Long, List<TrainingRecord>> byEmployee = new HashMap<>();
        records.findAllInOrder().forEach(r -> byEmployee.computeIfAbsent(r.getEmployee().getId(), k -> new ArrayList<>()).add(r));
        List<Row> rows = employees.findAll().stream().filter(e -> "ACTIVE".equals(e.getStatus())).map(e -> {
            Map<Long, TrainingSession> latest = latest(byEmployee.getOrDefault(e.getId(), List.of()), today);
            int oeb = 0;
            for (int i = 1; i <= 5 && missing(active, latest, i, today).isEmpty(); i++) oeb = i;
            return new Row(e.getId(), e.getEmployeeCode(), e.getFullName(), e.getJobRole(), oeb, active.stream().map(c -> cell(c, latest.get(c.getId()), today)).toList());
        }).toList();
        return new Matrix(active, rows);
    }

    /** Refused with the list of what is missing on that day. */
    @Transactional(readOnly = true)
    public void requireTrained(Employee employee, int oeb, LocalDate day) {
        var latest = latest(records.findByEmployeeInOrder(employee.getId()), day);
        List<String> open = missing(courses.findByStatusOrderByIdAsc(TrainingCourse.ACTIVE), latest, oeb, day);
        if (!open.isEmpty()) {
            throw conflict(employee.getEmployeeCode() + " is not trained for an OEB " + oeb + " product on " + day + "; missing or expired: " + String.join(", ", open));
        }
    }

    // ------------------------------------------------------------------ helpers

    /** The last session of each course up to that day; a failed one replaces an earlier pass. */
    private static Map<Long, TrainingSession> latest(List<TrainingRecord> inOrder, LocalDate day) {
        Map<Long, TrainingSession> latest = new HashMap<>();
        inOrder.stream().map(TrainingRecord::getSession).filter(s -> !s.getTrainedOn().isAfter(day)).forEach(s -> latest.put(s.getCourse().getId(), s));
        return latest;
    }

    private static List<String> missing(List<TrainingCourse> active, Map<Long, TrainingSession> latest, int oeb, LocalDate day) {
        return active.stream().filter(c -> c.neededFor(oeb)).filter(c -> {
            State s = cell(c, latest.get(c.getId()), day).state();
            return s != State.VALID && s != State.EXPIRING;
        }).map(TrainingCourse::getCourseCode).toList();
    }

    /** The day of expiry still counts. */
    private static Cell cell(TrainingCourse c, TrainingSession s, LocalDate day) {
        if (s == null) return new Cell(c.getId(), State.MISSING, null, null);
        State state = !s.isPassed() ? State.FAILED : s.getExpiresOn().isBefore(day) ? State.EXPIRED
                : s.getExpiresOn().isBefore(day.plusDays(EXPIRING_DAYS)) ? State.EXPIRING : State.VALID;
        return new Cell(c.getId(), state, s.getTrainedOn(), s.getExpiresOn());
    }
}
