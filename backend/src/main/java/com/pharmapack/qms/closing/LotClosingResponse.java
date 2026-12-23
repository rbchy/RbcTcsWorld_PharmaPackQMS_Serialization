package com.pharmapack.qms.closing;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** What is known now, what still blocks closing, and the closing itself once it exists. */
public record LotClosingResponse(Long batchId, BigDecimal lotSize, BigDecimal goodQuantity, BigDecimal rejectQuantity, Long packedUnits,
                                 Long unitsPerShipper, BigDecimal yieldMin, BigDecimal yieldMax, List<String> blockers, Closing closing) {

    public record Closing(Long id, BigDecimal startingQuantity, BigDecimal unusedQuantity, BigDecimal goodQuantity, BigDecimal rejectQuantity,
                          BigDecimal variance, BigDecimal yieldPercent, BigDecimal yieldMin, BigDecimal yieldMax, String yieldResult,
                          Long packedUnits, String explanation, String status, String closedBy, LocalDateTime closedAt) {
        /** Reads lazy references: call it inside a transaction. */
        public static Closing from(LotClosing c) {
            return new Closing(c.getId(), c.getStartingQuantity(), c.getUnusedQuantity(), c.getGoodQuantity(), c.getRejectQuantity(),
                    c.getVariance(), c.getYieldPercent(), c.getYieldMin(), c.getYieldMax(), c.getYieldResult(), c.getPackedUnits(),
                    c.getExplanation(), c.getStatus(), c.getClosedBy().getFullName(), c.getClosedAt());
        }
    }
}
