package com.pharmapack.qms.shipper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** The shipper log of one batch. Everything except the plan is null or empty until the plan exists. */
public record ShipperTracking(Long batchId, Plan plan, Long nextNumber, long plannedShippers, long goodShippers, long voided,
                              long cartonsPacked, long unitsPacked, List<Period> shifts, List<Log> logs) {

    public record Plan(int unitsPerCarton, int cartonsPerShipper, long firstShipperNumber, BigDecimal standardPerHour) {}

    /** firstNumber and lastNumber are null when nothing was packed. */
    public record Log(Long id, Long runId, String lineCode, Long shiftId, String shift, LocalDate workDate, int checkpointHour,
                      BigDecimal hoursWorked, Long firstNumber, Long lastNumber, int voided, long good, BigDecimal standard,
                      BigDecimal efficiencyPercent, String recordedBy, LocalDateTime recordedAt, String remarks) {}

    /** One shift on one day: the line of the paper production sheet. */
    public record Period(Long runId, String lineCode, Long shiftId, String shift, LocalDate workDate, Long firstNumber,
                         Long lastNumber, int voided, long good, BigDecimal standard, BigDecimal efficiencyPercent) {}
}
