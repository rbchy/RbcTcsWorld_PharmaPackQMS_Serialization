package com.pharmapack.qms.ipc;

import java.time.LocalDateTime;

public record InProcessCheckResponse(Long id, Long runId, String batchNumber, String lineCode, boolean sealOk, boolean printOk, int expectedCount,
                                     int actualCount, String result, int minutesLate, String remarks, String checkedBy, LocalDateTime checkedAt) {

    /** Reads lazy references: call it inside a transaction. */
    public static InProcessCheckResponse from(InProcessCheck c) {
        var run = c.getProductionRun();
        return new InProcessCheckResponse(c.getId(), run.getId(), run.getBatch().getBatchNumber(), run.getLine().getLineCode(), c.isSealOk(), c.isPrintOk(),
                c.getExpectedCount(), c.getActualCount(), c.isPassed() ? "PASS" : "FAIL", c.getMinutesLate(), c.getRemarks(), c.getCheckedBy().getFullName(), c.getCheckedAt());
    }
}
