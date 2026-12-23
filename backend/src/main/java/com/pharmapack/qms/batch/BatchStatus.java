package com.pharmapack.qms.batch;

public enum BatchStatus {
    CREATED, READY_FOR_PACKAGING, PACKAGING_IN_PROGRESS, PACKAGING_COMPLETED, QA_REVIEW, RELEASED, HOLD, REJECTED;

    /** No material, line clearance or production may be added while a batch is in one of these states. */
    public boolean isClosed() { return this == RELEASED || this == HOLD || this == REJECTED; }
}
