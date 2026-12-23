package com.pharmapack.qms.capa;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.CurrentUser;
import com.pharmapack.qms.deviation.*;
import com.pharmapack.qms.esignature.SignatureService;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static com.pharmapack.qms.common.Checks.conflict;
import static com.pharmapack.qms.common.Checks.required;

/** QA closes a CAPA with its effectiveness result, then the deviation once all its CAPAs are closed. Both are e-signed. */
@RestController
@RequestMapping("/api")
public class ClosureController {

    static final String CLOSED = "CLOSED";

    private final DeviationRepository deviations;
    private final CapaRepository capas;
    private final AuditTrailService audit;
    private final SignatureService signatures;

    public ClosureController(DeviationRepository deviations, CapaRepository capas, AuditTrailService audit, SignatureService signatures) {
        this.deviations = deviations;
        this.capas = capas;
        this.audit = audit;
        this.signatures = signatures;
    }

    public record CloseCapa(String effectivenessResult) {}
    public record CloseDeviation(String reason) {}

    @PostMapping("/capa/{id}/close")
    @Transactional
    public CapaActionResponse closeCapa(@PathVariable Long id, @RequestBody CloseCapa x) {
        CurrentUser.requireAnyRole("QA", "ADMIN");
        required(x.effectivenessResult(), "effectivenessResult");
        CapaAction c = capas.findById(id).orElseThrow(() -> new IllegalArgumentException("CAPA action not found: " + id));
        if (CLOSED.equals(c.getStatus())) throw conflict("This CAPA is already closed");
        String old = c.getStatus();
        c.setStatus(CLOSED);
        c.setCompletedDate(LocalDate.now());
        c.setEffectivenessResult(x.effectivenessResult());
        capas.save(c);
        signatures.sign("CapaAction", id, "CLOSE", x.effectivenessResult());
        audit.log("STATUS_CHANGE", "CapaAction", id, "status", old, CLOSED);
        return CapaActionResponse.from(c);
    }

    @PostMapping("/deviations/{id}/close")
    @Transactional
    public DeviationResponse closeDeviation(@PathVariable Long id, @RequestBody CloseDeviation x) {
        CurrentUser.requireAnyRole("QA", "ADMIN");
        required(x.reason(), "reason");
        Deviation d = deviations.findById(id).orElseThrow(() -> new IllegalArgumentException("Deviation not found: " + id));
        if (CLOSED.equals(d.getStatus())) throw conflict("This deviation is already closed");
        long open = capas.countByDeviationIdAndStatusNot(id, CLOSED);
        if (open > 0) throw conflict("Close its " + open + " open CAPA action(s) first");
        String old = d.getStatus();
        d.setStatus(CLOSED);
        d.setClosedAt(LocalDateTime.now());
        deviations.save(d);
        signatures.sign("Deviation", id, "CLOSE", x.reason());
        audit.log("STATUS_CHANGE", "Deviation", id, "status", old, CLOSED);
        return DeviationResponse.from(d);
    }
}
