package com.pharmapack.qms.production;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PackagingOrderResponse(Long id, String orderNumber, Long batchId, String batchNumber, String lineCode,
                                     BigDecimal plannedQuantity, LocalDateTime scheduledStart, LocalDateTime scheduledEnd,
                                     String status) {
    public static PackagingOrderResponse from(PackagingOrder o) {
        return new PackagingOrderResponse(o.getId(), o.getOrderNumber(), o.getBatch().getId(), o.getBatch().getBatchNumber(),
                o.getLine().getLineCode(), o.getPlannedQuantity(), o.getScheduledStart(), o.getScheduledEnd(), o.getStatus());
    }
}
