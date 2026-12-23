package com.pharmapack.qms.shipper;

import org.springframework.stereotype.Component;

/** Answers which shipper number a batch has reached, for modules that only need to quote it. */
@Component
public class ShipperNumbers {

    private final ShipperPlanRepository plans;
    private final ShipperLogRepository logs;

    public ShipperNumbers(ShipperPlanRepository plans, ShipperLogRepository logs) {
        this.plans = plans;
        this.logs = logs;
    }

    /** Null when the batch has no packing plan; one below the first number while nothing is packed yet. */
    public Long lastNumber(Long batchId) {
        return plans.findByBatchId(batchId).map(p -> ShipperService.nextNumber(p, logs.findByPlanIdOrderByIdAsc(p.getId())) - 1).orElse(null);
    }
}
