package com.pharmapack.qms.shipper;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.handover.*;
import com.pharmapack.qms.label.*;
import com.pharmapack.qms.production.*;
import com.pharmapack.qms.workforce.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static com.pharmapack.qms.common.Checks.*;

/**
 * Carton and shipper tracking. Shipper numbers run on through the whole batch: the system gives the first number of every
 * checkpoint, and so of every shift, as the last recorded number + 1. The user only enters the last number on the pallet.
 */
@Service
public class ShipperService {

    /** Every two hours; 10 and 12 are overtime. */
    static final Set<Integer> CHECKPOINTS = Set.of(2, 4, 6, 8, 10, 12);

    private final ShipperPlanRepository plans;
    private final ShipperLogRepository logs;
    private final BatchRepository batches;
    private final ShiftRepository shifts;
    private final ShiftHandoverRepository handovers;
    private final ProductionService production;
    private final UserRepository users;
    private final AuditTrailService audit;
    private final PalletRepository pallets;
    private final LabelPrintRepository labels;

    public ShipperService(ShipperPlanRepository plans, ShipperLogRepository logs, BatchRepository batches, ShiftRepository shifts,
                          ShiftHandoverRepository handovers, ProductionService production, UserRepository users, AuditTrailService audit,
                          PalletRepository pallets, LabelPrintRepository labels) {
        this.plans = plans;
        this.logs = logs;
        this.batches = batches;
        this.shifts = shifts;
        this.handovers = handovers;
        this.production = production;
        this.users = users;
        this.audit = audit;
        this.pallets = pallets;
        this.labels = labels;
    }

    public record PlanInput(Integer unitsPerCarton, Integer cartonsPerShipper, Long firstShipperNumber, BigDecimal standardPerHour) {}

    /** hoursWorked: only when the line ran shorter than the time since the last checkpoint. */
    public record LogInput(Long runId, Long shiftId, LocalDate workDate, Integer checkpointHour, BigDecimal hoursWorked,
                           Long lastNumber, Integer voided, String remarks) {}
    public record Correction(Long lastNumber, Integer voided, String reason) {}

    @Transactional(readOnly = true)
    public ShipperTracking get(Long batchId) {
        Batch batch = batches.findById(batchId).orElseThrow(() -> new IllegalArgumentException("Batch not found"));
        ShipperPlan plan = plans.findByBatchId(batchId).orElse(null);
        if (plan == null) return new ShipperTracking(batchId, null, null, 0, 0, 0, 0, 0, List.of(), List.of());
        return tracking(batch, plan, logs.findByPlanIdOrderByIdAsc(plan.getId()));
    }

    /** Sets the packing plan; it is fixed from the first logged shipper on. */
    @Transactional
    public ShipperTracking savePlan(Long batchId, PlanInput x) {
        atLeastOne(x.unitsPerCarton(), "unitsPerCarton");
        atLeastOne(x.cartonsPerShipper(), "cartonsPerShipper");
        positive(x.standardPerHour(), "standardPerHour");
        long first = x.firstShipperNumber() == null ? 1 : x.firstShipperNumber();
        if (first < 1) throw new IllegalArgumentException("firstShipperNumber must be at least 1");
        Batch batch = batches.findById(batchId).orElseThrow(() -> new IllegalArgumentException("Batch not found"));
        if (batch.getBatchStatus() != null && batch.getBatchStatus().isClosed()) throw conflict("Batch " + batch.getBatchNumber() + " is " + batch.getBatchStatus());

        ShipperPlan plan = plans.findForUpdate(batchId).orElseGet(ShipperPlan::new);
        boolean isNew = plan.getId() == null;
        if (!isNew && !logs.findByPlanIdOrderByIdAsc(plan.getId()).isEmpty()) throw conflict("The packing plan cannot change after shippers have been logged");
        if (!isNew && labels.existsByBatchId(batchId)) throw conflict("The packing plan cannot change after labels have been printed");
        plan.setBatch(batch);
        plan.setUnitsPerCarton(x.unitsPerCarton());
        plan.setCartonsPerShipper(x.cartonsPerShipper());
        plan.setFirstShipperNumber(first);
        plan.setStandardPerHour(x.standardPerHour());
        ShipperPlan saved = plans.save(plan);
        audit.log(isNew ? "CREATE" : "UPDATE", "ShipperPlan", saved.getId(), "plan", null, x.unitsPerCarton() + " units/carton, "
                + x.cartonsPerShipper() + " cartons/shipper, from no. " + first + ", " + x.standardPerHour() + "/hour");
        return tracking(batch, saved, List.of());
    }

    @Transactional
    public ShipperTracking log(LogInput x) {
        if (x.checkpointHour() == null || !CHECKPOINTS.contains(x.checkpointHour())) throw new IllegalArgumentException("checkpointHour must be 2, 4, 6, 8, 10 or 12");
        LocalDate day = required(x.workDate(), "workDate");
        if (day.isAfter(LocalDate.now().plusDays(1))) throw new IllegalArgumentException("workDate cannot be in the future");
        ProductionRun run = production.requireActive(x.runId());
        Batch batch = run.getBatch();
        ShipperPlan plan = plans.findForUpdate(batch.getId()).orElseThrow(() -> conflict("Set the packing plan of batch " + batch.getBatchNumber() + " first"));
        Shift shift = shifts.findById(required(x.shiftId(), "shiftId")).orElseThrow(() -> new IllegalArgumentException("Shift not found"));
        List<ShipperLog> earlier = logs.findByPlanIdOrderByIdAsc(plan.getId());

        requireShiftInCharge(run, shift, earlier);
        int since = previousCheckpoint(run, shift, day, x.checkpointHour(), earlier);
        BigDecimal span = BigDecimal.valueOf(x.checkpointHour() - since);
        BigDecimal hours = x.hoursWorked() == null ? span : positive(x.hoursWorked(), "hoursWorked");
        if (hours.compareTo(span) > 0) throw new IllegalArgumentException("hoursWorked cannot exceed the " + span + " hours since the last checkpoint");

        ShipperLog entry = new ShipperLog();
        entry.setPlan(plan);
        entry.setProductionRun(run);
        entry.setShift(shift);
        entry.setWorkDate(day);
        entry.setCheckpointHour(x.checkpointHour());
        entry.setHoursWorked(hours);
        entry.setFirstNumber(nextNumber(plan, earlier));
        entry.setStandardQuantity(plan.getStandardPerHour().multiply(hours).setScale(2, RoundingMode.HALF_UP));
        applyNumbers(entry, x.lastNumber(), x.voided(), x.remarks(), batch, plan, earlier);
        entry.setRecordedBy(currentUser());
        entry.setRecordedAt(LocalDateTime.now());
        ShipperLog saved = logs.save(entry);
        audit.log("CREATE", "ShipperLog", saved.getId(), "shippers", null, range(saved));
        return tracking(batch, plan, append(earlier, saved));
    }

    /** Only the newest entry can be corrected, and only until the shift has signed it over; the audit trail keeps the old figures. */
    @Transactional
    public ShipperTracking correct(Long id, Correction x) {
        required(x.reason(), "reason");
        ShipperLog entry = logs.findById(id).orElseThrow(() -> new IllegalArgumentException("Shipper log not found: " + id));
        ProductionRun run = production.requireActive(entry.getProductionRun().getId());
        Batch batch = run.getBatch();
        ShipperPlan plan = plans.findForUpdate(batch.getId()).orElseThrow();
        List<ShipperLog> all = logs.findByPlanIdOrderByIdAsc(plan.getId());
        if (!all.getLast().getId().equals(id)) throw conflict("Only the newest entry can be corrected; later shippers are numbered after this one");
        boolean signedOver = handovers.findFirstByProductionRunIdOrderByIdDesc(run.getId())
                .map(h -> !h.getHandedOverAt().isBefore(entry.getRecordedAt())).orElse(false);
        if (signedOver) throw conflict("This entry is part of a signed shift handover and can no longer be corrected");
        String old = range(entry);
        applyNumbers(entry, x.lastNumber(), x.voided(), x.reason(), batch, plan, all.subList(0, all.size() - 1));
        List<Pallet> stacked = pallets.findByBatchIdOrderByPalletNumberAsc(batch.getId());
        if (!stacked.isEmpty() && (entry.getLastNumber() < stacked.getLast().getLastShipper()
                || all.stream().mapToLong(ShipperLog::getVoided).sum() < stacked.stream().mapToLong(Pallet::getVoided).sum())) {
            throw conflict("Pallet " + stacked.getLast().getPalletNumber() + " already holds shippers up to " + stacked.getLast().getLastShipper() + "; correct the pallet first");
        }
        logs.save(entry);
        audit.log("CORRECT", "ShipperLog", id, "shippers", old, range(entry) + ": " + x.reason());
        return tracking(batch, plan, all);
    }

    // ------------------------------------------------------------------ rules

    static long nextNumber(ShipperPlan plan, List<ShipperLog> logs) {
        return logs.isEmpty() ? plan.getFirstShipperNumber() : logs.getLast().getLastNumber() + 1;
    }

    /** The shift that took the run over, or that logged last, is the one that logs; another shift needs a handover first. */
    private void requireShiftInCharge(ProductionRun run, Shift shift, List<ShipperLog> earlier) {
        Shift inCharge = handovers.findFirstByProductionRunIdOrderByIdDesc(run.getId()).map(ShiftHandover::getToShift)
                .orElseGet(() -> earlier.stream().filter(l -> l.getProductionRun().getId().equals(run.getId()))
                        .reduce((a, b) -> b).map(ShipperLog::getShift).orElse(null));
        if (inCharge != null && !inCharge.getId().equals(shift.getId())) {
            throw conflict(inCharge.getShiftName() + " has this run; hand it over before " + shift.getShiftName() + " logs shippers");
        }
    }

    /** 0 at the start of a shift. Checkpoints go forward only, and a finished shift is not reopened. */
    private static int previousCheckpoint(ProductionRun run, Shift shift, LocalDate day, int checkpoint, List<ShipperLog> earlier) {
        List<ShipperLog> ofRun = earlier.stream().filter(l -> l.getProductionRun().getId().equals(run.getId())).toList();
        if (ofRun.isEmpty()) return 0;
        ShipperLog last = ofRun.getLast();
        if (last.samePeriod(run, shift, day)) {
            if (checkpoint <= last.getCheckpointHour()) throw conflict("Hour " + last.getCheckpointHour() + " is already logged for this shift; choose a later checkpoint");
            return last.getCheckpointHour();
        }
        if (day.isBefore(last.getWorkDate()) || ofRun.stream().anyMatch(l -> l.samePeriod(run, shift, day))) {
            throw conflict("Shippers were already logged for a later shift");
        }
        return 0;
    }

    private static void applyNumbers(ShipperLog entry, Long lastNumber, Integer voidedInput, String remarks, Batch batch,
                                     ShipperPlan plan, List<ShipperLog> earlier) {
        long first = entry.getFirstNumber();
        long last = required(lastNumber, "lastNumber");
        if (last < first - 1) throw new IllegalArgumentException("The last shipper number cannot be below " + first + " (use " + (first - 1) + " if nothing was packed)");
        long count = last - first + 1;
        int voided = voidedInput == null ? 0 : voidedInput;
        if (voided < 0 || voided > count) throw new IllegalArgumentException("voided must be between 0 and the " + count + " shippers of this entry");
        entry.setLastNumber(last);
        entry.setVoided(voided);
        entry.setRemarks(remarks);

        boolean overPlan = good(earlier) + entry.goodShippers() > planned(batch, plan);
        if ((count == 0 || voided > 0 || overPlan) && (remarks == null || remarks.isBlank())) {
            throw new IllegalArgumentException("Remarks are required when "
                    + (count == 0 ? "nothing was packed" : voided > 0 ? "shippers are voided" : "more than the planned " + planned(batch, plan) + " shippers are packed"));
        }
    }

    /** Full and part shippers needed for the lot. */
    static long planned(Batch batch, ShipperPlan plan) {
        BigDecimal perShipper = BigDecimal.valueOf((long) plan.getUnitsPerCarton() * plan.getCartonsPerShipper());
        return batch.getLotSize().divide(perShipper, 0, RoundingMode.CEILING).longValueExact();
    }

    private static long good(List<ShipperLog> rows) { return rows.stream().mapToLong(ShipperLog::goodShippers).sum(); }

    // ------------------------------------------------------------------ response

    private static ShipperTracking tracking(Batch batch, ShipperPlan plan, List<ShipperLog> rows) {
        long good = good(rows);
        long cartons = good * plan.getCartonsPerShipper();
        return new ShipperTracking(batch.getId(),
                new ShipperTracking.Plan(plan.getUnitsPerCarton(), plan.getCartonsPerShipper(), plan.getFirstShipperNumber(), plan.getStandardPerHour()),
                nextNumber(plan, rows), planned(batch, plan), good, rows.stream().mapToLong(ShipperLog::getVoided).sum(),
                cartons, cartons * plan.getUnitsPerCarton(), periods(rows), rows.stream().map(ShipperService::toLog).toList());
    }

    private static ShipperTracking.Log toLog(ShipperLog l) {
        boolean packed = l.getLastNumber() >= l.getFirstNumber();
        return new ShipperTracking.Log(l.getId(), l.getProductionRun().getId(), l.getProductionRun().getLine().getLineCode(), l.getShift().getId(),
                l.getShift().getShiftName(), l.getWorkDate(), l.getCheckpointHour(), l.getHoursWorked(), packed ? l.getFirstNumber() : null,
                packed ? l.getLastNumber() : null, l.getVoided(), l.goodShippers(), l.getStandardQuantity(),
                percent(l.goodShippers(), l.getStandardQuantity()), l.getRecordedBy().getFullName(), l.getRecordedAt(), l.getRemarks());
    }

    private static List<ShipperTracking.Period> periods(List<ShipperLog> rows) {
        Map<String, List<ShipperLog>> groups = new LinkedHashMap<>();
        for (ShipperLog l : rows) {
            groups.computeIfAbsent(l.getProductionRun().getId() + "|" + l.getWorkDate() + "|" + l.getShift().getId(), k -> new ArrayList<>()).add(l);
        }
        return groups.values().stream().map(g -> {
            ShipperLog head = g.getFirst();
            List<ShipperLog> packed = g.stream().filter(l -> l.getLastNumber() >= l.getFirstNumber()).toList();
            BigDecimal standard = g.stream().map(ShipperLog::getStandardQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
            return new ShipperTracking.Period(head.getProductionRun().getId(), head.getProductionRun().getLine().getLineCode(), head.getShift().getId(),
                    head.getShift().getShiftName(), head.getWorkDate(), packed.isEmpty() ? null : packed.getFirst().getFirstNumber(),
                    packed.isEmpty() ? null : packed.getLast().getLastNumber(), g.stream().mapToInt(ShipperLog::getVoided).sum(),
                    good(g), standard, percent(good(g), standard));
        }).toList();
    }

    private static BigDecimal percent(long actual, BigDecimal standard) {
        return standard.signum() == 0 ? null : BigDecimal.valueOf(actual * 100).divide(standard, 1, RoundingMode.HALF_UP);
    }

    private static String range(ShipperLog l) {
        if (l.getLastNumber() < l.getFirstNumber()) return "none";
        return l.getFirstNumber() + "-" + l.getLastNumber() + (l.getVoided() > 0 ? ", " + l.getVoided() + " voided" : "");
    }

    private static List<ShipperLog> append(List<ShipperLog> rows, ShipperLog last) {
        List<ShipperLog> all = new ArrayList<>(rows);
        all.add(last);
        return all;
    }

    private static void atLeastOne(Integer v, String field) {
        if (required(v, field) < 1) throw new IllegalArgumentException(field + " must be at least 1");
    }

    private User currentUser() {
        Long id = CurrentUser.id();
        if (id == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        return users.findById(id).orElseThrow(() -> new IllegalArgumentException("User not found"));
    }
}
