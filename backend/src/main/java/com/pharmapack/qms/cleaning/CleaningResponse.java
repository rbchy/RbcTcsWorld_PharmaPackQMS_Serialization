package com.pharmapack.qms.cleaning;

import com.pharmapack.qms.auth.User;

import java.time.LocalDateTime;

public record CleaningResponse(Long id, Long lineId, String lineCode, String equipmentCode, CleaningType type, CleaningStatus status,
                               String previousBatch, String previousProduct, Integer previousOeb, String method, String remarks,
                               String cleanedByUsername, String cleanedBy, LocalDateTime cleanedAt, LocalDateTime validUntil,
                               String verifiedBy, LocalDateTime verifiedAt, String verificationReason) {

    /** Reads lazy references: call it inside a transaction. */
    static CleaningResponse from(LineCleaning c, long holdHours) {
        var batch = c.getLastRun() == null ? null : c.getLastRun().getBatch();
        return new CleaningResponse(c.getId(), c.getLine().getId(), c.getLine().getLineCode(), c.getEquipment() == null ? null : c.getEquipment().getEquipmentCode(),
                c.getType(), c.getStatus(), batch == null ? null : batch.getBatchNumber(), batch == null ? null : batch.getProduct().getProductCode(),
                batch == null ? null : batch.getProduct().getOeb(), c.getMethod(), c.getRemarks(), c.getCleanedBy().getUsername(), name(c.getCleanedBy()),
                c.getCleanedAt(), c.getCleanedAt().plusHours(holdHours), name(c.getVerifiedBy()), c.getVerifiedAt(), c.getVerificationReason());
    }

    private static String name(User u) { return u == null ? null : u.getFullName(); }
}
