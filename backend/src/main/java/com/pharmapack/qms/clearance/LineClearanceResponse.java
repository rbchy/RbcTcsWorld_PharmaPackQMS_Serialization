package com.pharmapack.qms.clearance;

import com.pharmapack.qms.auth.User;

import java.time.LocalDateTime;
import java.util.List;

public record LineClearanceResponse(Long id, Long batchId, String batchNumber, Long lineId, String lineCode,
                                    ClearanceStatus status, String performedByUsername, String performedBy, LocalDateTime performedAt,
                                    String decidedBy, LocalDateTime decidedAt, String comments, Long cleaningId, List<Check> checks) {

    public record Check(String code, String description, CheckResult result, String evidence, String remarks) {}

    /** Reads lazy references: call it inside a transaction. */
    public static LineClearanceResponse from(LineClearance c) {
        User performer = c.getPerformedBy();
        return new LineClearanceResponse(c.getId(), c.getBatch().getId(), c.getBatch().getBatchNumber(), c.getLine().getId(),
                c.getLine().getLineCode(), c.getStatus(), performer == null ? null : performer.getUsername(), name(performer),
                c.getPerformedAt(), name(c.getDecidedBy()), c.getDecidedAt(), c.getComments(), c.getCleaning() == null ? null : c.getCleaning().getId(),
                c.getChecks().stream().map(k -> new Check(k.getCheckCode(), k.getCheckDescription(), k.getResult(),
                        k.getEvidenceReference(), k.getRemarks())).toList());
    }

    private static String name(User u) { return u == null ? null : u.getFullName(); }
}
