package com.pharmapack.qms.label;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.label.BatchLabels.*;
import com.pharmapack.qms.label.LabelPrint.Type;
import com.pharmapack.qms.shipper.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.LongStream;

import static com.pharmapack.qms.common.Checks.*;

/**
 * Pallets, and the labels of shippers and pallets. Every label is recorded, and a second label with the same number needs a
 * reason, so that the labels in circulation can be accounted for. The barcode names one label of one batch: S12-000018 is
 * shipper 18 of the batch with id 12, P12-3 its third pallet.
 */
@Service
public class LabelService {

    static final int MOST_LABELS = 200;
    private static final Pattern CODE = Pattern.compile("([SP])(\\d{1,15})-(\\d{1,15})");

    private final PalletRepository pallets;
    private final LabelPrintRepository prints;
    private final ShipperPlanRepository plans;
    private final ShipperService shippers;
    private final BatchRepository batches;
    private final UserRepository users;
    private final AuditTrailService audit;

    public LabelService(PalletRepository pallets, LabelPrintRepository prints, ShipperPlanRepository plans, ShipperService shippers,
                        BatchRepository batches, UserRepository users, AuditTrailService audit) {
        this.pallets = pallets;
        this.prints = prints;
        this.plans = plans;
        this.shippers = shippers;
        this.batches = batches;
        this.users = users;
        this.audit = audit;
    }

    /** units: only for a single part shipper. */
    public record ShipperLabels(Long first, Long last, Long units, Integer copies, String reason) {}
    public record PalletInput(Long lastShipper, Integer voided, String reason) {}
    public record PalletLabel(Integer copies, String reason) {}

    @Transactional(readOnly = true)
    public BatchLabels get(Long batchId) {
        batch(batchId);
        return state(batchId);
    }

    // ------------------------------------------------------------------ labels

    @Transactional
    public Job printShippers(Long batchId, ShipperLabels x) {
        Batch batch = batch(batchId);
        lockPlan(batch);
        BatchLabels now = state(batchId);
        long first = required(x.first(), "first"), last = required(x.last(), "last");
        long lowest = shippers.get(batchId).plan().firstShipperNumber();
        if (first < lowest || last < first) throw new IllegalArgumentException("Choose shipper numbers from " + lowest + " on, the first not above the last");
        if (last - first >= MOST_LABELS) throw new IllegalArgumentException("At most " + MOST_LABELS + " labels at a time");
        long units = now.unitsPerShipper();
        if (x.units() != null) {
            if (first != last) throw new IllegalArgumentException("A different quantity is for one part shipper at a time");
            if (x.units() < 1 || x.units() > units) throw new IllegalArgumentException("units must be between 1 and " + units);
            units = x.units();
        }
        int copies = copies(x.copies());

        List<Print> earlier = now.prints().stream().filter(p -> p.type() == Type.SHIPPER).toList();
        long already = LongStream.rangeClosed(first, last).filter(n -> earlier.stream().anyMatch(p -> covers(p, n))).count();
        boolean allReprints = already == last - first + 1;
        requirePrintable(batch, Type.SHIPPER, allReprints);
        boolean overPlan = last > now.lastPlannedShipper();
        if (already > 0 || overPlan) reason(x.reason(), already > 0 ? already + " of these labels were already printed" : "more than the planned shippers are labelled");

        record(batch, Type.SHIPPER, first, last, units, copies, already > 0, x.reason());
        long each = units;
        List<Label> labels = LongStream.rangeClosed(first, last).mapToObj(n -> label(batch, Type.SHIPPER, n, now.lastPlannedShipper(), null, null, null, each)).toList();
        return new Job(labels, copies, state(batchId));
    }

    @Transactional
    public Job printPallet(Long palletId, PalletLabel x) {
        Pallet p = pallet(palletId);
        Batch batch = batch(p.getBatch().getId());
        lockPlan(batch);
        PalletRow row = state(batch.getId()).pallets().stream().filter(r -> r.id().equals(palletId)).findFirst().orElseThrow();
        requirePrintable(batch, Type.PALLET, row.labelled());
        if (row.labelled()) reason(x.reason(), "the label of this pallet was already printed");
        int copies = copies(x.copies());
        record(batch, Type.PALLET, row.palletNumber(), row.palletNumber(), row.units(), copies, row.labelled(), x.reason());
        return new Job(List.of(label(batch, Type.PALLET, row.palletNumber(), null, row.firstShipper(), row.lastShipper(), row.shippers(), row.units())),
                copies, state(batch.getId()));
    }

    /** Tells what a scanned label belongs to; 404 for a code that was never printed here. */
    @Transactional(readOnly = true)
    public Scan scan(String code) {
        Matcher m = CODE.matcher(code == null ? "" : code.trim().toUpperCase(Locale.ROOT));
        if (!m.matches()) throw unknown(code);
        Type type = m.group(1).equals("S") ? Type.SHIPPER : Type.PALLET;
        long number = Long.parseLong(m.group(3));
        Batch b = batches.findWithProduct(Long.valueOf(m.group(2))).orElseThrow(() -> unknown(code));
        BatchLabels s = state(b.getId());
        List<Print> of = s.prints().stream().filter(p -> p.type() == type && covers(p, number)).toList();
        if (of.isEmpty()) throw unknown(code);
        Integer pallet = type == Type.PALLET ? Integer.valueOf((int) number)
                : s.pallets().stream().filter(p -> p.firstShipper() <= number && number <= p.lastShipper()).map(PalletRow::palletNumber).findFirst().orElse(null);
        boolean packed = type == Type.PALLET || number <= s.lastPackedShipper();
        return new Scan(type, number, b.getId(), b.getBatchNumber(), b.getProduct().getProductName(), b.getBatchStatus().name(), packed, pallet,
                of.size(), of.getLast().printedAt());
    }

    // ------------------------------------------------------------------ pallets

    /** The first shipper is given by the system: the one after the last pallet. */
    @Transactional
    public BatchLabels createPallet(Long batchId, PalletInput x) {
        Batch batch = batch(batchId);
        lockPlan(batch);
        requireOpenForPallets(batch);
        List<Pallet> all = pallets.findByBatchIdOrderByPalletNumberAsc(batchId);
        Pallet p = new Pallet();
        p.setBatch(batch);
        p.setPalletNumber(all.size() + 1);
        p.setFirstShipper(state(batchId).nextPalletFirst());
        apply(p, x, all, shippers.get(batchId));
        p.setCreatedBy(currentUser());
        p.setCreatedAt(LocalDateTime.now());
        Pallet saved = pallets.save(p);
        audit.log("CREATE", "Pallet", saved.getId(), "shippers", null, "Pallet " + p.getPalletNumber() + ": " + range(p));
        return state(batchId);
    }

    /** Only the newest pallet, because the next one starts after it. */
    @Transactional
    public BatchLabels correctPallet(Long palletId, PalletInput x) {
        reason(x.reason(), "a pallet is corrected");
        Pallet p = pallet(palletId);
        Batch batch = batch(p.getBatch().getId());
        lockPlan(batch);
        requireOpenForPallets(batch);
        List<Pallet> all = pallets.findByBatchIdOrderByPalletNumberAsc(batch.getId());
        if (!all.getLast().getId().equals(palletId)) throw conflict("Only the newest pallet can be corrected; later pallets are numbered after this one");
        String old = range(p);
        apply(p, x, all.subList(0, all.size() - 1), shippers.get(batch.getId()));
        pallets.save(p);
        audit.log("CORRECT", "Pallet", palletId, "shippers", old, range(p) + ": " + x.reason());
        return state(batch.getId());
    }

    private static void apply(Pallet p, PalletInput x, List<Pallet> earlier, ShipperTracking packed) {
        long first = p.getFirstShipper(), last = required(x.lastShipper(), "lastShipper"), lastPacked = packed.nextNumber() - 1;
        if (last < first) throw new IllegalArgumentException("The last shipper of this pallet must be " + first + " or higher");
        if (last > lastPacked) throw conflict("Only shippers up to number " + lastPacked + " are logged as packed");
        int voided = x.voided() == null ? 0 : x.voided();
        if (voided < 0 || voided > last - first) throw new IllegalArgumentException("voided must leave at least one of the " + (last - first + 1) + " shippers on the pallet");
        long voidedSoFar = earlier.stream().mapToLong(Pallet::getVoided).sum() + voided;
        if (voidedSoFar > packed.voided()) throw conflict("Shipper Tracking recorded only " + packed.voided() + " voided shippers for this batch");
        p.setLastShipper(last);
        p.setVoided(voided);
    }

    // ------------------------------------------------------------------ rules

    private static void requirePrintable(Batch b, Type type, boolean onlyReprints) {
        BatchStatus s = b.getBatchStatus();
        if (s == BatchStatus.HOLD || s == BatchStatus.REJECTED) throw conflict("Batch " + b.getBatchNumber() + " is " + s + "; no labels are printed");
        // Pallets are often labelled after the lot is closed, shippers never; from then on only damaged labels are replaced.
        boolean over = type == Type.SHIPPER ? s.isClosed() : s == BatchStatus.RELEASED;
        if (over && !onlyReprints) throw conflict("Batch " + b.getBatchNumber() + " is " + s + "; only labels that exist can be printed again");
    }

    private static void requireOpenForPallets(Batch b) {
        BatchStatus s = b.getBatchStatus();
        if (s == BatchStatus.HOLD || s == BatchStatus.REJECTED || s == BatchStatus.RELEASED) throw conflict("Batch " + b.getBatchNumber() + " is " + s);
    }

    private static void reason(String reason, String why) {
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("A reason is required because " + why);
        if (reason.length() > 500) throw new IllegalArgumentException("reason is too long");
    }

    private static int copies(Integer copies) {
        int n = copies == null ? 1 : copies;
        if (n < 1 || n > 4) throw new IllegalArgumentException("copies must be between 1 and 4");
        return n;
    }

    private static boolean covers(Print p, long number) { return p.firstNumber() <= number && number <= p.lastNumber(); }

    // ------------------------------------------------------------------ helpers

    private void record(Batch batch, Type type, long first, long last, long units, int copies, boolean reprint, String reason) {
        LabelPrint p = new LabelPrint();
        p.setBatch(batch);
        p.setType(type);
        p.setFirstNumber(first);
        p.setLastNumber(last);
        p.setUnitsEach(units);
        p.setCopies(copies);
        p.setReprint(reprint);
        p.setReason(reason == null || reason.isBlank() ? null : reason.trim());
        p.setPrintedBy(currentUser());
        p.setPrintedAt(LocalDateTime.now());
        LabelPrint saved = prints.save(p);
        audit.log(reprint ? "REPRINT" : "PRINT", "LabelPrint", saved.getId(), type.name(), null,
                first + "-" + last + ", " + copies + (copies == 1 ? " copy" : " copies") + (p.getReason() == null ? "" : ": " + p.getReason()));
    }

    private BatchLabels state(Long batchId) {
        ShipperTracking t = shippers.get(batchId);
        List<LabelPrint> all = prints.findByBatchIdOrderByIdAsc(batchId);
        List<Pallet> stacked = pallets.findByBatchIdOrderByPalletNumberAsc(batchId);
        if (t.plan() == null) return new BatchLabels(batchId, null, null, null, null, null, 0, 0, List.of(), List.of());
        long full = (long) t.plan().unitsPerCarton() * t.plan().cartonsPerShipper(), start = t.plan().firstShipperNumber();
        List<LabelPrint> ofShippers = all.stream().filter(p -> p.getType() == Type.SHIPPER).toList();

        List<PalletRow> rows = stacked.stream().map(p -> new PalletRow(p.getId(), p.getPalletNumber(), p.getFirstShipper(), p.getLastShipper(), p.getVoided(),
                p.shippers(), p.shippers() * full - shortfall(p, ofShippers, full),
                all.stream().anyMatch(l -> l.getType() == Type.PALLET && l.covers(p.getPalletNumber())), p.getCreatedBy().getFullName(), p.getCreatedAt())).toList();
        return new BatchLabels(batchId, full, ofShippers.stream().mapToLong(LabelPrint::getLastNumber).max().orElse(start - 1) + 1,
                start + t.plannedShippers() - 1, stacked.isEmpty() ? start : stacked.getLast().getLastShipper() + 1, t.nextNumber() - 1, t.goodShippers(),
                stacked.stream().mapToLong(Pallet::shippers).sum(), rows,
                all.stream().map(p -> new Print(p.getId(), p.getType(), p.getFirstNumber(), p.getLastNumber(), p.getUnitsEach(), p.getCopies(), p.isReprint(),
                        p.getReason(), p.getPrintedBy().getFullName(), p.getPrintedAt())).toList());
    }

    /** What part shippers on the pallet hold less than full ones; the newest label of a number counts. */
    private static long shortfall(Pallet p, List<LabelPrint> labels, long full) {
        if (labels.stream().allMatch(l -> l.getUnitsEach() == full)) return 0;
        return LongStream.rangeClosed(p.getFirstShipper(), p.getLastShipper())
                .map(n -> labels.stream().filter(l -> l.covers(n)).reduce((a, b) -> b).map(l -> full - l.getUnitsEach()).orElse(0L)).sum();
    }

    private static Label label(Batch b, Type type, long number, Long of, Long first, Long last, Long count, long units) {
        String code = type == Type.SHIPPER ? "S%d-%06d".formatted(b.getId(), number) : "P%d-%d".formatted(b.getId(), number);
        var p = b.getProduct();
        return new Label(type, code, number, of, first, last, count, units, b.getBatchNumber(), p.getProductCode(), p.getProductName(), p.getStrength(),
                b.getManufacturingDate(), b.getExpiryDate());
    }

    private void lockPlan(Batch b) {
        plans.findForUpdate(b.getId()).orElseThrow(() -> conflict("Set the packing plan of batch " + b.getBatchNumber() + " in Shipper Tracking first"));
    }

    private static String range(Pallet p) { return p.getFirstShipper() + "-" + p.getLastShipper() + (p.getVoided() > 0 ? ", " + p.getVoided() + " voided" : ""); }
    private Batch batch(Long id) { return batches.findWithProduct(id).orElseThrow(() -> new IllegalArgumentException("Batch not found")); }
    private Pallet pallet(Long id) { return pallets.findById(id).orElseThrow(() -> new IllegalArgumentException("Pallet not found")); }
    private static ResponseStatusException unknown(String code) { return new ResponseStatusException(HttpStatus.NOT_FOUND, "No label with code " + code + " was printed here"); }

    private User currentUser() {
        Long id = CurrentUser.id();
        if (id == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        return users.findById(id).orElseThrow(() -> new IllegalArgumentException("User not found"));
    }
}
