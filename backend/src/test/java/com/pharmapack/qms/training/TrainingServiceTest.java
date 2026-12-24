package com.pharmapack.qms.training;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.esignature.SignatureService;
import com.pharmapack.qms.training.TrainingService.*;
import com.pharmapack.qms.workforce.*;
import org.junit.jupiter.api.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TrainingServiceTest {

    private static final LocalDate TODAY = LocalDate.now();

    private final TrainingCourseRepository courses = mock(TrainingCourseRepository.class);
    private final TrainingSessionRepository sessions = mock(TrainingSessionRepository.class);
    private final TrainingRecordRepository records = mock(TrainingRecordRepository.class);
    private final EmployeeRepository employees = mock(EmployeeRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final SignatureService signatures = mock(SignatureService.class);
    private final TrainingService service = new TrainingService(courses, sessions, records, employees, users, signatures, mock(AuditTrailService.class));

    private final TrainingCourse gmp = TrainingCourse.builder().id(1L).courseCode("GMP").validMonths(12).status("ACTIVE").build();
    private final TrainingCourse potent = TrainingCourse.builder().id(2L).courseCode("OEB45").validMonths(12).minOeb(4).status("ACTIVE").build();
    private final Employee ann = Employee.builder().id(5L).employeeCode("E-5").fullName("Ann").jobRole("PACKER").build();
    private final Employee ben = Employee.builder().id(6L).employeeCode("E-6").fullName("Ben").jobRole("PACKER").build();
    private final List<TrainingRecord> stored = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(courses.findByStatusOrderByIdAsc("ACTIVE")).thenReturn(List.of(gmp, potent));
        when(courses.findById(1L)).thenReturn(Optional.of(gmp));
        when(courses.findById(2L)).thenReturn(Optional.of(potent));
        when(employees.findAll()).thenReturn(List.of(ann, ben));
        when(employees.findAllById(any())).thenAnswer(i -> {
            List<Employee> found = new ArrayList<>();
            for (Object id : (Iterable<?>) i.getArgument(0)) { if (id.equals(5L)) found.add(ann); if (id.equals(6L)) found.add(ben); }
            return found;
        });
        when(sessions.save(any())).thenAnswer(i -> { TrainingSession s = i.getArgument(0); s.setId(1L); return s; });
        when(records.saveAll(any())).thenAnswer(i -> { List<TrainingRecord> r = i.getArgument(0); stored.addAll(r); return r; });
        when(records.findAllInOrder()).thenAnswer(i -> inOrder(null));
        when(records.findByEmployeeInOrder(any())).thenAnswer(i -> inOrder(i.getArgument(0)));
        User trainer = User.builder().id(9L).username("lead").fullName("Lead").build();
        when(users.findById(9L)).thenReturn(Optional.of(trainer));
        TestLogin.as(trainer, "SUPERVISOR");
    }

    @AfterEach
    void tearDown() { TestLogin.clear(); }

    private List<TrainingRecord> inOrder(Long employeeId) {
        return stored.stream().filter(r -> employeeId == null || r.getEmployee().getId().equals(employeeId))
                .sorted(Comparator.comparing(r -> r.getSession().getTrainedOn())).toList();
    }

    private void train(TrainingCourse c, LocalDate day, boolean passed, Long... who) {
        service.train(new Train(c.getId(), day, passed, List.of(who), passed ? null : "Test not passed"));
    }

    private String refusal(Employee e, int oeb, LocalDate day) {
        var x = assertThrows(ResponseStatusException.class, () -> service.requireTrained(e, oeb, day));
        assertEquals(409, x.getStatusCode().value());
        return x.getReason();
    }

    @Test
    void anUntrainedPersonIsRefusedWithWhatIsMissing() {
        assertTrue(refusal(ann, 2, TODAY).endsWith(": GMP"));
        assertTrue(refusal(ann, 4, TODAY).endsWith(": GMP, OEB45"));
    }

    @Test
    void aGroupIsTrainedWithOneSignature() {
        train(gmp, TODAY, true, 5L, 6L);
        assertDoesNotThrow(() -> service.requireTrained(ann, 3, TODAY));
        assertDoesNotThrow(() -> service.requireTrained(ben, 3, TODAY));
        assertTrue(refusal(ann, 4, TODAY).endsWith(": OEB45"));
        verify(signatures, times(1)).sign(eq("TrainingSession"), any(), eq("TRAINED"), any());
    }

    @Test
    void aTrainingCountsFromItsDayUntilTheDayItExpires() {
        LocalDate day = TODAY.minusMonths(6);
        train(gmp, day, true, 5L);
        refusal(ann, 1, day.minusDays(1));
        assertDoesNotThrow(() -> service.requireTrained(ann, 1, day));
        assertDoesNotThrow(() -> service.requireTrained(ann, 1, day.plusMonths(12)));
        refusal(ann, 1, day.plusMonths(12).plusDays(1));
    }

    @Test
    void aLaterFailedTestEndsAnEarlierPass() {
        train(gmp, TODAY.minusDays(10), true, 5L);
        train(gmp, TODAY, false, 5L);
        refusal(ann, 1, TODAY);
    }

    @Test
    void theMatrixShowsTheHighestClassForEachPerson() {
        train(gmp, TODAY, true, 5L, 6L);
        train(potent, TODAY, true, 6L);
        Matrix m = service.matrix();
        assertEquals(3, m.employees().get(0).upToOeb());
        assertEquals(5, m.employees().get(1).upToOeb());
        assertEquals(State.MISSING, m.employees().get(0).cells().get(1).state());
        stored.clear();
        assertEquals(0, service.matrix().employees().getFirst().upToOeb());
    }

    @Test
    void impossibleSessionsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> train(gmp, TODAY.plusDays(1), true, 5L));
        assertThrows(IllegalArgumentException.class, () -> train(gmp, TODAY, true));
        assertThrows(IllegalArgumentException.class, () -> train(gmp, TODAY, true, 99L));
        assertThrows(IllegalArgumentException.class, () -> service.train(new Train(1L, TODAY, false, List.of(5L), null)));
        assertTrue(stored.isEmpty());
    }
}
