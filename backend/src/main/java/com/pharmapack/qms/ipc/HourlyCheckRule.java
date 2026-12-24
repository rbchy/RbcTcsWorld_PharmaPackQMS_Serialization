package com.pharmapack.qms.ipc;

import com.pharmapack.qms.production.ProductionRun;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static com.pharmapack.qms.common.Checks.conflict;

/** When the next check of a run is due, and what waits for it. Production entries stop while a check failed or is overdue. */
@Component
public class HourlyCheckRule {

    private final InProcessCheckRepository checks;
    private final long intervalMinutes;
    private final long graceMinutes;

    public HourlyCheckRule(InProcessCheckRepository checks, @Value("${pharmapack.ipc.interval-minutes}") long intervalMinutes,
                           @Value("${pharmapack.ipc.grace-minutes}") long graceMinutes) {
        this.checks = checks;
        this.intervalMinutes = intervalMinutes;
        this.graceMinutes = graceMinutes;
    }

    /** An interval after the last check, or after the start of the run. */
    public LocalDateTime dueAt(ProductionRun run) {
        return checks.findFirstByProductionRunIdOrderByIdDesc(run.getId()).map(InProcessCheck::getCheckedAt).orElse(run.getStartedAt()).plusMinutes(intervalMinutes);
    }

    /** 0 while the grace lasts. */
    int minutesLate(ProductionRun run, LocalDateTime now) {
        if (!run.isIpcRequired()) return 0;
        long late = Duration.between(dueAt(run), now).toMinutes();
        return late > graceMinutes ? (int) late : 0;
    }

    /** Runs from before the hourly checks existed are left alone. */
    public void requireInTime(ProductionRun run) {
        if (minutesLate(run, LocalDateTime.now()) > 0) {
            throw conflict("The hourly in-process check of run #" + run.getId() + " was due at " + dueAt(run).format(DateTimeFormatter.ofPattern("HH:mm")) + "; record it first");
        }
    }

    public void requirePassed(ProductionRun run) {
        if (!run.isIpcRequired()) return;
        checks.findFirstByProductionRunIdOrderByIdDesc(run.getId()).filter(c -> !c.isPassed()).ifPresent(c -> {
            throw conflict("The last in-process check of run #" + run.getId() + " failed; correct the line and record a passed check first");
        });
    }
}
