package com.pharmapack.qms.cleaning;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.batch.Batch;
import com.pharmapack.qms.esignature.SignatureService;
import com.pharmapack.qms.master.*;
import com.pharmapack.qms.product.Product;
import com.pharmapack.qms.production.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

import static com.pharmapack.qms.common.Checks.conflict;
import static com.pharmapack.qms.common.Checks.required;

/**
 * The cleaning and use log of a line, and the containment rules. A line is cleared for a batch only when it was cleaned after
 * its last run, a second person checked it, the cleaning is not too old, and the line is built for the OEB class of the product.
 */
@Service
public class CleaningService {

    /** From this class on, residues are a matter for QA. */
    static final int POTENT = 4;

    private final LineCleaningRepository cleanings;
    private final LineRepository lines;
    private final EquipmentRepository equipment;
    private final ProductionRunRepository runs;
    private final UserRepository users;
    private final SignatureService signatures;
    private final AuditTrailService audit;
    private final long holdHours;

    public CleaningService(LineCleaningRepository cleanings, LineRepository lines, EquipmentRepository equipment, ProductionRunRepository runs,
                           UserRepository users, SignatureService signatures, AuditTrailService audit,
                           @Value("${pharmapack.cleaning.hold-hours}") long holdHours) {
        this.cleanings = cleanings;
        this.lines = lines;
        this.equipment = equipment;
        this.runs = runs;
        this.users = users;
        this.signatures = signatures;
        this.audit = audit;
        this.holdHours = holdHours;
    }

    /** equipmentId empty: the whole line. */
    public record Clean(Long lineId, Long equipmentId, CleaningType type, String method, String remarks) {}
    public enum Decision { VERIFY, REJECT }
    public record Verify(Decision decision, String reason) {}

    @Transactional(readOnly = true)
    public List<CleaningResponse> list() { return cleanings.findTop100ByOrderByIdDesc().stream().map(this::response).toList(); }

    @Transactional(readOnly = true)
    public List<CleaningResponse> byIds(Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : cleanings.findByIdInOrderByIdAsc(ids).stream().map(this::response).toList();
    }

    @Transactional
    public CleaningResponse record(Clean x) {
        required(x.type(), "type");
        required(x.method(), "method");
        PackagingLine line = lines.findForUpdate(required(x.lineId(), "lineId")).orElseThrow(() -> new IllegalArgumentException("Packaging line not found"));
        Equipment machine = x.equipmentId() == null ? null
                : equipment.findById(x.equipmentId()).orElseThrow(() -> new IllegalArgumentException("Equipment not found"));
        runs.findFirstByLineIdAndStatus(line.getId(), ProductionRun.IN_PROGRESS).ifPresent(r -> { throw conflict(ProductionRun.stillRunning(r)); });
        LineCleaning saved = cleanings.save(LineCleaning.builder().line(line).equipment(machine)
                .lastRun(runs.findFirstByLineIdOrderByIdDesc(line.getId()).orElse(null)).type(x.type()).method(x.method().trim()).remarks(x.remarks())
                .status(CleaningStatus.CLEANED).cleanedBy(currentUser()).cleanedAt(LocalDateTime.now()).build());
        audit.log("CREATE", "LineCleaning", saved.getId(), "status", null, line.getLineCode() + ": " + saved.getType() + ", " + saved.getStatus());
        return response(saved);
    }

    @Transactional
    public CleaningResponse verify(Long id, Verify x) {
        CurrentUser.requireAnyRole("SUPERVISOR", "QA", "ADMIN");
        required(x.decision(), "decision");
        required(x.reason(), "reason");
        LineCleaning c = cleanings.findById(id).orElseThrow(() -> new IllegalArgumentException("Cleaning not found: " + id));
        if (c.getStatus() != CleaningStatus.CLEANED) throw conflict("This cleaning is already " + c.getStatus());
        User checker = currentUser();
        if (c.getCleanedBy().getId().equals(checker.getId())) throw conflict("A second person must check: you recorded this cleaning yourself");
        Integer previous = c.getLastRun() == null ? null : c.getLastRun().getBatch().getProduct().getOeb();
        if (previous != null && previous >= POTENT && !CurrentUser.hasAnyRole("QA", "ADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "The line ran an OEB " + previous + " product; QA must check this cleaning");
        }
        CleaningStatus status = x.decision() == Decision.VERIFY ? CleaningStatus.VERIFIED : CleaningStatus.REJECTED;
        c.setStatus(status);
        c.setVerifiedBy(checker);
        c.setVerifiedAt(LocalDateTime.now());
        c.setVerificationReason(x.reason());
        cleanings.save(c);
        signatures.sign("LineCleaning", id, x.decision().name(), x.reason());
        audit.log("STATUS_CHANGE", "LineCleaning", id, "status", CleaningStatus.CLEANED, status);
        return response(c);
    }

    /** The cleaning that a line clearance for this batch rests on; refused with the reason when there is none. */
    @Transactional(readOnly = true)
    public LineCleaning requireReady(Batch batch, PackagingLine line) {
        requireContained(batch.getProduct(), line);
        String where = "Line " + line.getLineCode();
        LineCleaning c = cleanings.findFirstByLineIdAndEquipmentIsNullOrderByIdDesc(line.getId())
                .orElseThrow(() -> conflict(where + " has no cleaning record; clean the line and record it first"));
        ProductionRun last = runs.findFirstByLineIdOrderByIdDesc(line.getId()).orElse(null);
        if (last != null && (c.getLastRun() == null || !last.getId().equals(c.getLastRun().getId()))) {
            throw conflict(where + " has run batch " + last.getBatch().getBatchNumber() + " since its last cleaning; clean it first");
        }
        if (c.getStatus() != CleaningStatus.VERIFIED) {
            throw conflict(c.getStatus() == CleaningStatus.REJECTED ? "The last cleaning of line " + line.getLineCode() + " was rejected; clean it again"
                    : "The cleaning of line " + line.getLineCode() + " waits for the check by a second person");
        }
        if (c.getCleanedAt().plusHours(holdHours).isBefore(LocalDateTime.now())) {
            throw conflict("The cleaning of line " + line.getLineCode() + " is older than " + holdHours + " hours; clean it again");
        }
        if (last != null && c.getType() != CleaningType.MAJOR && !last.getBatch().getProduct().getId().equals(batch.getProduct().getId())) {
            throw conflict("The product changes from " + last.getBatch().getProduct().getProductCode() + " to " + batch.getProduct().getProductCode() + "; a MAJOR cleaning is needed");
        }
        return c;
    }

    /** The product has an OEB class, and the line is built for it. */
    public void requireContained(Product product, PackagingLine line) {
        int oeb = product.requireOeb();
        if (oeb > line.getMaxOeb()) {
            throw conflict("Product " + product.getProductCode() + " is OEB " + oeb + ", but line " + line.getLineCode() + " is approved up to OEB " + line.getMaxOeb());
        }
    }

    private CleaningResponse response(LineCleaning c) { return CleaningResponse.from(c, holdHours); }

    private User currentUser() {
        Long id = CurrentUser.id();
        if (id == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        return users.findById(id).orElseThrow(() -> new IllegalArgumentException("User not found"));
    }
}
