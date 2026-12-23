package com.pharmapack.qms.handover;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.esignature.SignatureService;
import com.pharmapack.qms.production.*;
import com.pharmapack.qms.shipper.ShipperNumbers;
import com.pharmapack.qms.workforce.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Function;

import static com.pharmapack.qms.common.Checks.conflict;
import static com.pharmapack.qms.common.Checks.required;

/**
 * The outgoing shift hands a running production run over with its totals and open issues. The run stands still in the
 * system until someone from the incoming shift accepts it; both sides sign.
 */
@Service
public class ShiftHandoverService {

    private final ShiftHandoverRepository handovers;
    private final ProductionRunRepository runs;
    private final ProductionEntryRepository entries;
    private final ShiftRepository shifts;
    private final ShipperNumbers shippers;
    private final UserRepository users;
    private final AuditTrailService audit;
    private final SignatureService signatures;

    public ShiftHandoverService(ShiftHandoverRepository handovers, ProductionRunRepository runs, ProductionEntryRepository entries,
                                ShiftRepository shifts, ShipperNumbers shippers, UserRepository users, AuditTrailService audit, SignatureService signatures) {
        this.handovers = handovers;
        this.runs = runs;
        this.entries = entries;
        this.shifts = shifts;
        this.shippers = shippers;
        this.users = users;
        this.audit = audit;
        this.signatures = signatures;
    }

    public record HandOver(Long runId, Long fromShiftId, Long toShiftId, EquipmentCondition equipmentCondition, String openIssues, String instructions) {}
    public record Accept(String remarks) {}

    @Transactional(readOnly = true)
    public List<ShiftHandoverResponse> list(Long batchId) {
        var rows = batchId == null ? handovers.findTop100ByOrderByIdDesc() : handovers.findByProductionRunBatchIdOrderByIdAsc(batchId);
        return rows.stream().map(ShiftHandoverResponse::from).toList();
    }

    @Transactional
    public ShiftHandoverResponse handOver(HandOver x) {
        required(x.equipmentCondition(), "equipmentCondition");
        if (x.openIssues() == null || x.openIssues().isBlank()) throw new IllegalArgumentException("openIssues is required; write None if there are none");
        Shift from = shift(x.fromShiftId(), "fromShiftId");
        Shift to = shift(x.toShiftId(), "toShiftId");
        if (from.getId().equals(to.getId())) throw new IllegalArgumentException("A run is handed over to a different shift");
        ProductionRun run = runs.findForUpdate(required(x.runId(), "runId")).orElseThrow(() -> new IllegalArgumentException("Production run not found"));
        if (!ProductionRun.IN_PROGRESS.equals(run.getStatus())) throw conflict("Production run #" + run.getId() + " is " + run.getStatus() + "; only a running one is handed over");

        ShiftHandover previous = handovers.findFirstByProductionRunIdOrderByIdDesc(run.getId()).orElse(null);
        if (previous != null) {
            if (previous.getStatus() == HandoverStatus.PENDING) throw conflict("The previous handover of this run is not accepted yet");
            if (!previous.getToShift().getId().equals(from.getId())) {
                throw conflict("This run was last handed over to " + previous.getToShift().getShiftName() + ", so only that shift can hand it over");
            }
        }
        long since = previous == null ? 0 : previous.getLastEntryId();
        List<ProductionEntry> own = entries.findByProductionRunIdAndIdGreaterThanOrderByIdAsc(run.getId(), since);

        ShiftHandover h = new ShiftHandover();
        h.setProductionRun(run);
        h.setFromShift(from);
        h.setToShift(to);
        h.setQuantityProduced(sum(own, ProductionEntry::getQuantityProduced));
        h.setQuantityGood(sum(own, ProductionEntry::getQuantityGood));
        h.setQuantityReject(sum(own, ProductionEntry::getQuantityReject));
        h.setLastEntryId(own.isEmpty() ? since : own.getLast().getId());
        h.setLastShipperNumber(shippers.lastNumber(run.getBatch().getId()));
        h.setEquipmentCondition(x.equipmentCondition());
        h.setOpenIssues(x.openIssues());
        h.setInstructions(x.instructions());
        h.setStatus(HandoverStatus.PENDING);
        h.setHandedOverBy(currentUser());
        h.setHandedOverAt(LocalDateTime.now());
        ShiftHandover saved = handovers.save(h);
        signatures.sign("ShiftHandover", saved.getId(), "HAND_OVER", from.getShiftName() + " to " + to.getShiftName());
        audit.log("CREATE", "ShiftHandover", saved.getId(), "status", null, HandoverStatus.PENDING);
        return ShiftHandoverResponse.from(saved);
    }

    @Transactional
    public ShiftHandoverResponse accept(Long id, Accept x) {
        ShiftHandover h = handovers.findById(id).orElseThrow(() -> new IllegalArgumentException("Shift handover not found: " + id));
        if (h.getStatus() != HandoverStatus.PENDING) throw conflict("This handover is already accepted");
        User incoming = currentUser();
        if (h.getHandedOverBy().getId().equals(incoming.getId())) {
            throw conflict("The next shift must accept: you handed this run over yourself");
        }
        h.setStatus(HandoverStatus.ACCEPTED);
        h.setAcceptedBy(incoming);
        h.setAcceptedAt(LocalDateTime.now());
        h.setAcceptanceRemarks(x.remarks());
        handovers.save(h);
        signatures.sign("ShiftHandover", id, "ACCEPT", x.remarks() == null || x.remarks().isBlank() ? "Handover accepted" : x.remarks());
        audit.log("STATUS_CHANGE", "ShiftHandover", id, "status", HandoverStatus.PENDING, HandoverStatus.ACCEPTED);
        return ShiftHandoverResponse.from(h);
    }

    private Shift shift(Long id, String field) {
        return shifts.findById(required(id, field)).orElseThrow(() -> new IllegalArgumentException("Shift not found"));
    }

    private User currentUser() {
        Long id = CurrentUser.id();
        if (id == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        return users.findById(id).orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    private static BigDecimal sum(List<ProductionEntry> rows, Function<ProductionEntry, BigDecimal> value) {
        return rows.stream().map(value).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
