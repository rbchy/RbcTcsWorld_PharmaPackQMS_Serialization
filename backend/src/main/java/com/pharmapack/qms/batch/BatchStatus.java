package com.pharmapack.qms.batch;

public enum BatchStatus {
    CREATED, READY_FOR_PACKAGING, PACKAGING_IN_PROGRESS, PACKAGING_COMPLETED, QA_REVIEW, RELEASED, HOLD, REJECTED;

    /** No material, line clearance or production may be added: packaging is over, or the batch is stopped. */
    public boolean isClosed() {
        return this == PACKAGING_COMPLETED || this == QA_REVIEW || this == RELEASED || this == HOLD || this == REJECTED;
    }
}
