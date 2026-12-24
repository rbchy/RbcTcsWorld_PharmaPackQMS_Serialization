package com.pharmapack.qms.demo;

import com.pharmapack.qms.aql.*;
import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.CurrentUser;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.batchrecord.BatchRecordService;
import com.pharmapack.qms.capa.*;
import com.pharmapack.qms.cleaning.*;
import com.pharmapack.qms.clearance.*;
import com.pharmapack.qms.closing.LotClosingService;
import com.pharmapack.qms.demo.DemoActors.Actor;
import com.pharmapack.qms.deviation.DeviationController;
import com.pharmapack.qms.handover.*;
import com.pharmapack.qms.ipc.InProcessCheckService;
import com.pharmapack.qms.label.LabelService;
import com.pharmapack.qms.line.*;
import com.pharmapack.qms.master.PackagingLine;
import com.pharmapack.qms.pmc.PmcService;
import com.pharmapack.qms.production.*;
import com.pharmapack.qms.qa.QAReviewController;
import com.pharmapack.qms.serialization.*;
import com.pharmapack.qms.shipper.ShipperService;
import com.pharmapack.qms.training.TrainingService;
import com.pharmapack.qms.workforce.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static com.pharmapack.qms.common.Checks.conflict;

/**
 * One batch from the packaging order to the release, for a presentation. It takes the same steps as the screens, through the
 * same rules: a broken rule stops the demo and nothing of it is kept.
 *
 * The figures: 14,400 units planned in 100 shippers of 144. Shippers 1 to 98 are packed, one is voided, the last holds 136:
 * 13,960 good, 240 rejected, 200 unused. The yield is 98.31 %.
 */
@Service
public class DemoBatchService {

    private static final int SERIALS = 12;

    private final boolean enabled;
    private final DemoActors actors;
    private final DemoMasterData master;
    private final AuditTrailService audit;
    private final BatchService batches;
    private final PackagingOrderController orders;
    private final WorkforceController workforce;
    private final ShiftRepository shifts;
    private final PmcService pmc;
    private final ShipperService shippers;
    private final LabelService labels;
    private final LineClearanceService clearance;
    private final ProductionService production;
    private final ShiftHandoverService handovers;
    private final LineSimulatorService plc;
    private final SerializationController serials;
    private final SerializationWorkflowService serialSteps;
    private final AqlController aql;
    private final DeviationController deviations;
    private final CapaController capas;
    private final ClosureController closures;
    private final LotClosingService closing;
    private final QAReviewController reviews;
    private final BatchRecordService records;
    private final CleaningService cleaning;
    private final InProcessCheckService inProcess;
    private final TrainingService training;

    public DemoBatchService(@Value("${pharmapack.demo.enabled}") boolean enabled, DemoActors actors, DemoMasterData master, AuditTrailService audit,
                            BatchService batches, PackagingOrderController orders, WorkforceController workforce, ShiftRepository shifts, PmcService pmc,
                            ShipperService shippers, LabelService labels, LineClearanceService clearance, ProductionService production,
                            ShiftHandoverService handovers, LineSimulatorService plc, SerializationController serials,
                            SerializationWorkflowService serialSteps, AqlController aql, DeviationController deviations, CapaController capas,
                            ClosureController closures, LotClosingService closing, QAReviewController reviews, BatchRecordService records,
                            CleaningService cleaning, InProcessCheckService inProcess, TrainingService training) {
        this.enabled = enabled;
        this.actors = actors;
        this.master = master;
        this.audit = audit;
        this.batches = batches;
        this.orders = orders;
        this.workforce = workforce;
        this.shifts = shifts;
        this.pmc = pmc;
        this.shippers = shippers;
        this.labels = labels;
        this.clearance = clearance;
        this.production = production;
        this.handovers = handovers;
        this.plc = plc;
        this.serials = serials;
        this.serialSteps = serialSteps;
        this.aql = aql;
        this.deviations = deviations;
        this.capas = capas;
        this.closures = closures;
        this.closing = closing;
        this.reviews = reviews;
        this.records = records;
        this.cleaning = cleaning;
        this.inProcess = inProcess;
        this.training = training;
    }

    public record Result(Long batchId, String batchNumber, BatchStatus status) {}

    public boolean enabled() { return enabled; }

    /** release: false leaves the batch complete but unreleased, so the presenter can sign the release. */
    @Transactional
    public Result create(boolean release) {
        CurrentUser.requireAnyRole("ADMIN");
        if (!enabled) throw conflict("Demo batches are switched off on this system");
        List<Shift> plan = shifts.findAll();
        if (plan.size() < 2) throw conflict("The demo needs two shifts; add them in Planning first");
        Shift early = plan.get(0), late = plan.get(1);
        LocalDate today = LocalDate.now();

        Actor lead = actors.prepare("demo.lead", "Demo Lead, first shift", "SUPERVISOR");
        Actor nextLead = actors.prepare("demo.lead2", "Demo Lead, second shift", "SUPERVISOR");
        Actor operator = actors.prepare("demo.operator", "Demo Operator", "OPERATOR");
        Actor qa = actors.prepare("demo.qa", "Demo QA", "QA");

        // ---- planning
        PackagingLine line = master.line();
        BatchResponse batch = batches.create("DEMO-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMdd-HHmmss")), master.product().getId(),
                dec("14400"), today.minusDays(10), today.minusDays(10).plusYears(2));
        Long id = batch.id();
        String number = batch.batchNumber();
        audit.log("CREATE_DEMO", "Batch", id, "batchNumber", null, number + ": demo data, made in one step");
        List<Employee> crew = master.freeCrew(4, today);
        trainCrew(qa, crew, today);
        actors.as(lead, () -> {
            orders.create(new PackagingOrderController.Create("PO-" + number, id, line.getId(), dec("14400"), today.atTime(7, 0), today.atTime(19, 0)));
            String[] duties = {"Feeding", "Cartoner", "Case packing", "Palletising"};
            for (int i = 0; i < crew.size(); i++) {
                workforce.assign(new WorkforceController.Assign(id, line.getId(), (i < 2 ? early : late).getId(), crew.get(i).getId(), today, duties[i], i == 3 ? 60 : 0));
            }
            return shippers.savePlan(id, new ShipperService.PlanInput(4, 36, 1L, dec("10")));
        });

        // ---- packaging material: received, inspected, released, issued
        Long cartons = releasedLot(lead, operator, qa, "DEMO-CTN", "Printed Carton (demo)", "EA", number, "10000");
        Long foil = releasedLot(lead, operator, qa, "DEMO-FOIL", "Blister Foil (demo)", "M", number, "5000");
        Long leaflets = releasedLot(lead, operator, qa, "DEMO-LFT", "Leaflet (demo)", "EA", number, "10000");
        actors.as(operator, () -> {
            pmc.issue(cartons, new PmcService.Move(id, dec("3700"), null));
            pmc.issue(foil, new PmcService.Move(id, dec("2000"), null));
            return pmc.issue(leaflets, new PmcService.Move(id, dec("3700"), null));
        });
        actors.as(lead, () -> labels.printShippers(id, new LabelService.ShipperLabels(1L, 100L, null, 1, null)));

        // ---- the line is cleaned, and checked by a second person
        Long cleaned = actors.as(operator, () -> cleaning.record(new CleaningService.Clean(line.getId(), null, CleaningType.MAJOR, "Vacuumed, wiped and dried by the cleaning procedure", null))).id();
        actors.as(lead, () -> cleaning.verify(cleaned, new CleaningService.Verify(CleaningService.Decision.VERIFY, "Visually clean, nothing left behind")));

        // ---- line clearance by the lead, approved by QA
        List<LineClearanceService.Answer> answers = Arrays.stream(ClearanceCheckItem.values())
                .map(item -> new LineClearanceService.Answer(item, CheckResult.PASS, null, null)).toList();
        Long clearanceId = actors.as(lead, () -> clearance.perform(new LineClearanceService.Perform(id, line.getId(), answers, "Line empty and clean"))).id();
        actors.as(qa, () -> clearance.decide(clearanceId, new LineClearanceService.Decide(LineClearanceService.Decision.APPROVE, "Checked at the line")));

        // ---- first shift
        Long run = actors.as(lead, () -> {
            batches.status(id, BatchStatus.PACKAGING_IN_PROGRESS);
            Long r = production.start(new ProductionService.RunCreate(id, line.getId(), null)).id();
            log(r, early, today, 2, 20, 0, null);
            log(r, early, today, 4, 41, 1, "Shipper 34 crushed by the case packer");
            log(r, early, today, 6, 60, 0, null);
            log(r, early, today, 8, 80, 0, null);
            return r;
        });
        actors.as(operator, () -> {
            check(run, false, "Weak seals on 120 blisters; they are rejected and the sealing temperature is corrected");
            return check(run, true, null);
        });
        actors.as(operator, () -> production.record(new ProductionService.EntryCreate(run, dec("11700"), dec("11500"), dec("200"), operator.user().getId(), "First shift")));
        serialise(operator, id, number, batch.expiryDate());
        Long deviation = actors.as(lead, () -> deviations.create(new DeviationController.Create("DEV-" + number, id, "Blister seal fault at start-up",
                "Weak seals on 120 blisters after the start. The blisters were rejected and the sealing temperature was corrected.", "MINOR")).id());

        // ---- handover, second shift
        Long handover = actors.as(lead, () -> handovers.handOver(new ShiftHandoverService.HandOver(run, early.getId(), late.getId(), EquipmentCondition.RUNNING,
                "Watch the sealing temperature", "Check the seals every 30 minutes")).id());
        actors.as(nextLead, () -> {
            handovers.accept(handover, new ShiftHandoverService.Accept("Counted and accepted"));
            log(run, late, today, 2, 98, 0, null);
            check(run, true, null);
            return production.record(new ProductionService.EntryCreate(run, dec("2500"), dec("2460"), dec("40"), operator.user().getId(), "Second shift"));
        });
        actors.as(operator, () -> {
            labels.printShippers(id, new LabelService.ShipperLabels(98L, 98L, 136L, 1, "Last shipper is part full"));
            pallet(id, 48, 1);
            pallet(id, 96, 0);
            pallet(id, 98, 0);
            pmc.giveBack(cartons, new PmcService.Move(id, dec("152"), null));
            pmc.reconcile(cartons, new PmcService.Reconcile(id, dec("3520"), dec("28"), null));
            pmc.giveBack(foil, new PmcService.Move(id, dec("120"), null));
            pmc.reconcile(foil, new PmcService.Reconcile(id, dec("1860"), dec("20"), null));
            pmc.giveBack(leaflets, new PmcService.Move(id, dec("160"), null));
            return pmc.reconcile(leaflets, new PmcService.Reconcile(id, dec("3520"), dec("20"), null));
        });

        // ---- quality: AQL, deviation with its CAPA, lot closing, final review
        actors.as(qa, () -> {
            aql.create(new AqlController.Create(id, master.aqlPlan().getId(), null, 1, "One print smudge"));
            Long capa = capas.create(new CapaController.Create(deviation, "CORRECTIVE", "Add the sealing temperature to the start-up check", qa.user().getId(), today.plusDays(14))).id();
            closures.closeCapa(capa, new ClosureController.CloseCapa("No weak seal in the 300 blisters checked afterwards"));
            return closures.closeDeviation(deviation, new ClosureController.CloseDeviation("Cause found and corrected"));
        });
        actors.as(nextLead, () -> {
            production.finish(run, new ProductionService.Finish("Batch complete"));
            return closing.close(id, new LotClosingService.Close(dec("14400"), dec("200"), null));
        });
        BatchStatus end = actors.as(qa, () -> {
            batches.status(id, BatchStatus.QA_REVIEW);
            reviews.create(new QAReviewController.Create(id, "FINAL", "PASS", "Record complete"));
            return release ? records.release(id, "Every check of the batch record passes").batch().batchStatus() : BatchStatus.QA_REVIEW;
        });
        return new Result(id, number, end);
    }

    private Long releasedLot(Actor lead, Actor operator, Actor qa, String code, String name, String uom, String batchNumber, String quantity) {
        Long lot = actors.as(lead, () -> pmc.receive(new PmcService.Receive(master.material(code, name, uom).getId(), master.supplier().getId(),
                code + "-" + batchNumber, dec(quantity), LocalDate.now().plusYears(2), "Demo data"))).id();
        actors.as(operator, () -> pmc.inspect(lot, new PmcService.Inspect(20, 0, true, "PASS", null)));
        actors.as(qa, () -> pmc.dispose(lot, new PmcService.Disposition(PmcService.Decision.RELEASE, "Meets its specification")));
        return lot;
    }

    /** Only what is missing or about to expire, one signed session per course. */
    private void trainCrew(Actor trainer, List<Employee> crew, LocalDate today) {
        var matrix = training.matrix();
        for (var course : matrix.courses()) {
            List<Long> open = matrix.employees().stream().filter(r -> crew.stream().anyMatch(e -> e.getId().equals(r.employeeId())))
                    .filter(r -> r.cells().stream().anyMatch(c -> c.courseId().equals(course.getId()) && c.state() != TrainingService.State.VALID))
                    .map(TrainingService.Row::employeeId).toList();
            if (!open.isEmpty()) actors.as(trainer, () -> training.train(new TrainingService.Train(course.getId(), today, true, open, "Demo data")));
        }
    }

    private com.pharmapack.qms.ipc.InProcessCheckResponse check(Long run, boolean seal, String remarks) {
        return inProcess.record(new InProcessCheckService.Record(run, seal, true, 144, 144, remarks));
    }

    private void log(Long run, Shift shift, LocalDate day, int hour, long last, int voided, String remarks) {
        shippers.log(new ShipperService.LogInput(run, shift.getId(), day, hour, null, last, voided, remarks));
    }

    private void pallet(Long batchId, long lastShipper, int voided) {
        var pallets = labels.createPallet(batchId, new LabelService.PalletInput(lastShipper, voided, null)).pallets();
        labels.printPallet(pallets.getLast().id(), new LabelService.PalletLabel(2, null));
    }

    /** Eleven good units in one case, one refused by the camera. Skipped when the line simulator is in a fault or an emergency stop. */
    private void serialise(Actor operator, Long batchId, String batchNumber, LocalDate expiry) {
        boolean started = plc.state() == PlcState.STOPPED && plc.start() == PlcState.RUNNING;
        if (plc.state() != PlcState.RUNNING) return;
        try {
            actors.as(operator, () -> {
                List<String> good = new ArrayList<>();
                for (var unit : serials.commission(new SerializationController.Commission(batchId, SERIALS, "UNIT", null))) {
                    String serial = unit.serialNumber();
                    boolean misprint = good.size() == SERIALS - 1;
                    serialSteps.print(serial);
                    serialSteps.verify(serial, serial, misprint ? "UNREADABLE" : batchNumber, expiry.toString());
                    if (misprint) serialSteps.decommission(serial, DecommissionReason.WRONG_LOT, "Lot number unreadable");
                    else {
                        serialSteps.commission(serial);
                        good.add(serial);
                    }
                }
                String box = serials.commission(new SerializationController.Commission(batchId, 1, "CASE", null)).getFirst().serialNumber();
                return serials.aggregate(new SerializationController.Aggregate(box, good));
            });
        } finally {
            if (started) plc.stop();
        }
    }

    private static BigDecimal dec(String v) { return new BigDecimal(v); }
}
