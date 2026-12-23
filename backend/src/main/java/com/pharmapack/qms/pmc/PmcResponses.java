package com.pharmapack.qms.pmc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** What the PMC endpoints and the Digital Batch Record return; entities never leave the module. */
public final class PmcResponses {

    private PmcResponses() {}

    public record Lot(Long id, String lotNumber, Long materialId, String materialCode, String materialName, String uom,
                      Long supplierId, String supplierName, BigDecimal receivedQuantity, BigDecimal availableQuantity,
                      LocalDate expiryDate, LotStatus status, LocalDateTime receivedAt) {
        public static Lot from(MaterialLot l) {
            var m = l.getMaterial();
            return new Lot(l.getId(), l.getLotNumber(), m.getId(), m.getMaterialCode(), m.getMaterialName(), m.getUom(),
                    l.getSupplier() == null ? null : l.getSupplier().getId(), l.getSupplierName(),
                    l.getReceivedQuantity(), l.getQuantity(), l.getExpiryDate(), l.getStatus(), l.getReceivedAt());
        }
    }

    public record Inspection(Long id, Long lotId, Long inspectedBy, LocalDateTime inspectedAt, Integer sampleSize,
                             Integer defectsFound, boolean coaVerified, String result, String remarks) {
        public static Inspection from(MaterialInspection i) {
            return new Inspection(i.getId(), i.getMaterialLot().getId(), i.getInspectedBy(), i.getInspectedAt(),
                    i.getSampleSize(), i.getDefectsFound(), i.isCoaVerified(), i.getResult(), i.getRemarks());
        }
    }

    public record Movement(Long id, Long lotId, String lotNumber, String materialCode, String materialName,
                           String supplierName, Long batchId, String batchNumber, TransactionType type,
                           BigDecimal quantity, String uom, Long performedBy, LocalDateTime performedAt, String remarks) {
        public static Movement from(MaterialTransaction t) {
            var l = t.getMaterialLot();
            var m = l.getMaterial();
            var b = t.getBatch();
            return new Movement(t.getId(), l.getId(), l.getLotNumber(), m.getMaterialCode(), m.getMaterialName(),
                    l.getSupplierName(), b == null ? null : b.getId(), b == null ? null : b.getBatchNumber(),
                    t.getTransactionType(), t.getQuantity(), m.getUom(), t.getPerformedBy(), t.getPerformedAt(), t.getRemarks());
        }
    }

    public record Reconciled(Long id, Long batchId, String batchNumber, Long lotId, String lotNumber, String materialCode,
                             BigDecimal issuedQuantity, BigDecimal returnedQuantity, BigDecimal usedQuantity,
                             BigDecimal rejectedQuantity, BigDecimal variance, String status, LocalDateTime calculatedAt,
                             String remarks) {
        public static Reconciled from(MaterialReconciliation r) {
            var l = r.getMaterialLot();
            return new Reconciled(r.getId(), r.getBatch().getId(), r.getBatch().getBatchNumber(), l.getId(), l.getLotNumber(),
                    l.getMaterial().getMaterialCode(), r.getIssuedQuantity(), r.getReturnedQuantity(), r.getUsedQuantity(),
                    r.getRejectedQuantity(), r.getVariance(), r.getStatus(), r.getCalculatedAt(), r.getRemarks());
        }
    }
}
