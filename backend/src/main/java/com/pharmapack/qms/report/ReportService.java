package com.pharmapack.qms.report;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.CurrentUser;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.closing.*;
import com.pharmapack.qms.deviation.DeviationRepository;
import com.pharmapack.qms.pmc.*;
import com.pharmapack.qms.production.ProductionEntryRepository;
import com.pharmapack.qms.report.Report.*;
import com.pharmapack.qms.shipper.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static com.pharmapack.qms.report.Report.Kind.*;

/** Reads the figures that the other modules recorded; it calculates nothing that they have already decided. */
@Service
public class ReportService {

    /** Stand for an open period; both fit a MySQL DATETIME. */
    private static final LocalDate EARLIEST = LocalDate.of(1900, 1, 1), LATEST = LocalDate.of(9000, 1, 1);
    static final String NOT_RECONCILED = "NOT_RECONCILED";

    private final BatchRepository batches;
    private final ProductionEntryRepository entries;
    private final LotClosingRepository closings;
    private final DeviationRepository deviations;
    private final ShipperLogRepository shipperLogs;
    private final ShipperService shippers;
    private final MaterialTransactionRepository movements;
    private final MaterialReconciliationRepository materialReconciliations;
    private final AuditTrailService audit;

    public ReportService(BatchRepository batches, ProductionEntryRepository entries, LotClosingRepository closings, DeviationRepository deviations,
                         ShipperLogRepository shipperLogs, ShipperService shippers, MaterialTransactionRepository movements,
                         MaterialReconciliationRepository materialReconciliations, AuditTrailService audit) {
        this.batches = batches;
        this.entries = entries;
        this.closings = closings;
        this.deviations = deviations;
        this.shipperLogs = shipperLogs;
        this.shippers = shippers;
        this.movements = movements;
        this.materialReconciliations = materialReconciliations;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Report get(String name, LocalDate from, LocalDate to) { return build(ReportType.of(name), from, to); }

    /** One report, or "all" for a workbook with one sheet each. Every export leaves a line in the audit trail. */
    @Transactional
    public byte[] excel(String name, LocalDate from, LocalDate to) {
        List<ReportType> types = "all".equals(name) ? List.of(ReportType.values()) : List.of(ReportType.of(name));
        List<Report> reports = types.stream().map(t -> build(t, from, to)).toList();
        byte[] file = ExcelWriter.write(reports, CurrentUser.username(), LocalDateTime.now());
        audit.log("EXPORT", "Report", name, "period", null, ExcelWriter.period(from, to));
        return file;
    }

    private Report build(ReportType type, LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) throw new IllegalArgumentException("The from date must not be after the to date");
        LocalDate first = from == null ? EARLIEST : from, last = to == null ? LATEST : to;
        List<Column> columns = switch (type) {
            case BATCHES -> columns("Batch", TEXT, "Product code", TEXT, "Product", TEXT, "Lot size", NUMBER, "Status", TEXT, "Manufactured", DATE,
                    "Expiry", DATE, "Good", NUMBER, "Reject", NUMBER, "Yield %", PERCENT, "Yield result", TEXT, "Open deviations", NUMBER);
            case YIELD -> columns("Closed at", DATETIME, "Batch", TEXT, "Product code", TEXT, "Product", TEXT, "Starting", NUMBER, "Unused", NUMBER,
                    "Good", NUMBER, "Reject", NUMBER, "Variance", NUMBER, "Yield %", PERCENT, "Min %", PERCENT, "Max %", PERCENT, "Result", TEXT,
                    "Lot", TEXT, "Closed by", TEXT, "Explanation", TEXT);
            case SHIPPERS -> columns("Work date", DATE, "Shift", TEXT, "Line", TEXT, "Batch", TEXT, "Product code", TEXT, "First number", NUMBER,
                    "Last number", NUMBER, "Voided", NUMBER, "Good shippers", NUMBER, "Standard", NUMBER, "Efficiency %", PERCENT);
            case MATERIALS -> columns("First issued", DATETIME, "Batch", TEXT, "Material code", TEXT, "Material", TEXT, "Lot", TEXT, "Supplier", TEXT,
                    "Unit", TEXT, "Issued", NUMBER, "Returned", NUMBER, "Used", NUMBER, "Rejected", NUMBER, "Variance", NUMBER, "Reconciliation", TEXT);
        };
        List<List<Object>> rows = switch (type) {
            case BATCHES -> batchRows(from, to, first, last);
            case YIELD -> yieldRows(first, last);
            case SHIPPERS -> shipperRows(first, last);
            case MATERIALS -> materialRows(first, last);
        };
        return new Report(type.title, type.sheet, type.dateBasis, from, to, columns, rows);
    }

    // ------------------------------------------------------------------ rows

    /** A batch without a manufacturing date appears only when no period is asked for. */
    private List<List<Object>> batchRows(LocalDate from, LocalDate to, LocalDate first, LocalDate last) {
        Map<Long, ProductionEntryRepository.BatchTotal> output = new HashMap<>();
        entries.totalsByBatch().forEach(t -> output.put(t.getBatchId(), t));
        Map<Long, LotClosing> closed = new HashMap<>();
        closings.findByStatus(LotClosing.CLOSED).forEach(c -> closed.put(c.getBatch().getId(), c));
        Map<Long, Integer> open = new HashMap<>();
        deviations.findAll().stream().filter(d -> d.getBatch() != null && !"CLOSED".equals(d.getStatus())).forEach(d -> open.merge(d.getBatch().getId(), 1, Integer::sum));

        return batches.findAllWithProduct().stream()
                .filter(b -> b.getManufacturingDate() == null ? from == null && to == null : within(b.getManufacturingDate(), first, last))
                .sorted(Comparator.comparing(Batch::getId))
                .map(b -> {
                    var made = output.get(b.getId());
                    LotClosing c = closed.get(b.getId());
                    return row(b.getBatchNumber(), b.getProduct().getProductCode(), b.getProduct().getProductName(), b.getLotSize(), b.getBatchStatus().name(),
                            b.getManufacturingDate(), b.getExpiryDate(), made == null ? BigDecimal.ZERO : made.getGood(), made == null ? BigDecimal.ZERO : made.getReject(),
                            c == null ? null : c.getYieldPercent(), c == null ? null : c.getYieldResult(), open.getOrDefault(b.getId(), 0));
                }).toList();
    }

    private List<List<Object>> yieldRows(LocalDate first, LocalDate last) {
        return closings.findByClosedAtGreaterThanEqualAndClosedAtLessThanOrderByClosedAtAsc(first.atStartOfDay(), last.plusDays(1).atStartOfDay()).stream()
                .map(c -> row(c.getClosedAt(), c.getBatch().getBatchNumber(), c.getBatch().getProduct().getProductCode(), c.getBatch().getProduct().getProductName(),
                        c.getStartingQuantity(), c.getUnusedQuantity(), c.getGoodQuantity(), c.getRejectQuantity(), c.getVariance(), c.getYieldPercent(),
                        c.getYieldMin(), c.getYieldMax(), c.getYieldResult(), c.getStatus(), c.getClosedBy().getFullName(), c.getExplanation()))
                .toList();
    }

    /** One row per shift, as on the paper production sheet. */
    private List<List<Object>> shipperRows(LocalDate first, LocalDate last) {
        List<List<Object>> rows = new ArrayList<>();
        for (Long batchId : shipperLogs.batchesPackedBetween(first, last)) {
            Batch b = batches.findWithProduct(batchId).orElseThrow();
            shippers.get(batchId).shifts().stream().filter(p -> within(p.workDate(), first, last))
                    .forEach(p -> rows.add(row(p.workDate(), p.shift(), p.lineCode(), b.getBatchNumber(), b.getProduct().getProductCode(), p.firstNumber(),
                            p.lastNumber(), p.voided(), p.good(), p.standard(), p.efficiencyPercent())));
        }
        rows.sort(Comparator.comparing(r -> (LocalDate) r.getFirst()));
        return rows;
    }

    private record Use(Long batchId, Long lotId) {}

    /** One row per batch and material lot, also when it has not been reconciled yet. */
    private List<List<Object>> materialRows(LocalDate first, LocalDate last) {
        Map<Use, List<MaterialTransaction>> uses = new LinkedHashMap<>();
        movements.findByBatchIsNotNullOrderByIdAsc()
                .forEach(t -> uses.computeIfAbsent(new Use(t.getBatch().getId(), t.getMaterialLot().getId()), k -> new ArrayList<>()).add(t));
        Map<Use, MaterialReconciliation> reconciled = new HashMap<>();
        materialReconciliations.findAll().forEach(r -> reconciled.put(new Use(r.getBatch().getId(), r.getMaterialLot().getId()), r));

        List<List<Object>> rows = new ArrayList<>();
        uses.forEach((use, moves) -> {
            MaterialTransaction t = moves.getFirst();
            if (!within(t.getPerformedAt().toLocalDate(), first, last)) return;
            MaterialLot lot = t.getMaterialLot();
            MaterialReconciliation r = reconciled.get(use);
            // Material moved after the calculation: the old figures no longer describe the batch.
            boolean valid = r != null && !MaterialReconciliation.RECALCULATION_REQUIRED.equals(r.getStatus());
            rows.add(row(t.getPerformedAt(), t.getBatch().getBatchNumber(), lot.getMaterial().getMaterialCode(), lot.getMaterial().getMaterialName(),
                    lot.getLotNumber(), lot.getSupplierName(), lot.getMaterial().getUom(), total(moves, TransactionType.ISSUE), total(moves, TransactionType.RETURN),
                    valid ? r.getUsedQuantity() : null, valid ? r.getRejectedQuantity() : null, valid ? r.getVariance() : null, r == null ? NOT_RECONCILED : r.getStatus()));
        });
        return rows;
    }

    // ------------------------------------------------------------------ helpers

    private static BigDecimal total(List<MaterialTransaction> moves, TransactionType type) {
        return moves.stream().filter(m -> m.getTransactionType() == type).map(MaterialTransaction::getQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static boolean within(LocalDate day, LocalDate first, LocalDate last) { return !day.isBefore(first) && !day.isAfter(last); }

    /** List.of would refuse the empty cells. */
    private static List<Object> row(Object... cells) { return Arrays.asList(cells); }

    private static List<Column> columns(Object... nameAndKind) {
        List<Column> all = new ArrayList<>();
        for (int i = 0; i < nameAndKind.length; i += 2) all.add(new Column((String) nameAndKind[i], (Kind) nameAndKind[i + 1]));
        return all;
    }
}
