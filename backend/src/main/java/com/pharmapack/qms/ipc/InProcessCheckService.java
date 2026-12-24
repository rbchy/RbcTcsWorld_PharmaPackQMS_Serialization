package com.pharmapack.qms.ipc;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.production.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

import static com.pharmapack.qms.common.Checks.required;

/** The hourly check of a running line. The person and the time come from the system, never from the form. */
@Service
public class InProcessCheckService {

    private final InProcessCheckRepository checks;
    private final HourlyCheckRule rule;
    private final ProductionService production;
    private final ProductionRunRepository runs;
    private final UserRepository users;
    private final AuditTrailService audit;

    public InProcessCheckService(InProcessCheckRepository checks, HourlyCheckRule rule, ProductionService production, ProductionRunRepository runs,
                                 UserRepository users, AuditTrailService audit) {
        this.checks = checks;
        this.rule = rule;
        this.production = production;
        this.runs = runs;
        this.users = users;
        this.audit = audit;
    }

    public record Record(Long runId, Boolean sealOk, Boolean printOk, Integer expectedCount, Integer actualCount, String remarks) {}
    /** One running line and its next check. */
    public record Due(Long runId, String batchNumber, String lineCode, LocalDateTime dueAt, boolean overdue, String lastResult) {}

    @Transactional(readOnly = true)
    public List<InProcessCheckResponse> list(Long batchId) {
        var rows = batchId == null ? checks.findTop100ByOrderByIdDesc() : checks.findByProductionRunBatchIdOrderByIdAsc(batchId);
        return rows.stream().map(InProcessCheckResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<Due> due() {
        LocalDateTime now = LocalDateTime.now();
        return runs.findAllWithRefs().stream().filter(r -> ProductionRun.IN_PROGRESS.equals(r.getStatus())).map(r -> new Due(r.getId(),
                r.getBatch().getBatchNumber(), r.getLine().getLineCode(), rule.dueAt(r), rule.minutesLate(r, now) > 0,
                checks.findFirstByProductionRunIdOrderByIdDesc(r.getId()).map(c -> c.isPassed() ? "PASS" : "FAIL").orElse(null))).toList();
    }

    @Transactional
    public InProcessCheckResponse record(Record x) {
        boolean seal = required(x.sealOk(), "sealOk"), print = required(x.printOk(), "printOk");
        int expected = required(x.expectedCount(), "expectedCount"), actual = required(x.actualCount(), "actualCount");
        if (expected < 1 || actual < 0) throw new IllegalArgumentException("expectedCount must be at least 1 and actualCount must not be negative");
        ProductionRun run = production.requireActive(x.runId());
        LocalDateTime now = LocalDateTime.now();
        int late = rule.minutesLate(run, now);
        boolean passed = seal && print && expected == actual, silent = x.remarks() == null || x.remarks().isBlank();
        if (!passed && silent) throw new IllegalArgumentException("Remarks are required for a failed check: what is wrong, and what happens to the packs since the last good check");
        if (late > 0 && silent) throw new IllegalArgumentException("Remarks are required: this check is " + late + " minutes late");
        Long userId = CurrentUser.id();
        if (userId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        InProcessCheck saved = checks.save(InProcessCheck.builder().productionRun(run).sealOk(seal).printOk(print).expectedCount(expected).actualCount(actual)
                .passed(passed).minutesLate(late).remarks(x.remarks()).checkedAt(now)
                .checkedBy(users.findById(userId).orElseThrow(() -> new IllegalArgumentException("User not found"))).build());
        audit.log("CREATE", "InProcessCheck", saved.getId(), "result", null, "Run #" + run.getId() + ": " + (passed ? "PASS" : "FAIL"));
        return InProcessCheckResponse.from(saved);
    }
}
