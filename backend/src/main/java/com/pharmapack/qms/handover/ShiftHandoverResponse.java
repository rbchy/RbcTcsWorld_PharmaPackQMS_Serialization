package com.pharmapack.qms.handover;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ShiftHandoverResponse(Long id, Long runId, Long batchId, String batchNumber, String lineCode, String fromShift,
                                    String toShift, BigDecimal quantityProduced, BigDecimal quantityGood, BigDecimal quantityReject, Long lastShipperNumber,
                                    EquipmentCondition equipmentCondition, String openIssues, String instructions, HandoverStatus status,
                                    String handedOverBy, LocalDateTime handedOverAt, String acceptedBy, LocalDateTime acceptedAt,
                                    String acceptanceRemarks) {

    /** Reads lazy references: call it inside a transaction. */
    public static ShiftHandoverResponse from(ShiftHandover h) {
        var run = h.getProductionRun();
        return new ShiftHandoverResponse(h.getId(), run.getId(), run.getBatch().getId(), run.getBatch().getBatchNumber(),
                run.getLine().getLineCode(), h.getFromShift().getShiftName(), h.getToShift().getShiftName(), h.getQuantityProduced(),
                h.getQuantityGood(), h.getQuantityReject(), h.getLastShipperNumber(), h.getEquipmentCondition(), h.getOpenIssues(), h.getInstructions(),
                h.getStatus(), h.getHandedOverBy().getFullName(), h.getHandedOverAt(),
                h.getAcceptedBy() == null ? null : h.getAcceptedBy().getFullName(), h.getAcceptedAt(), h.getAcceptanceRemarks());
    }
}
