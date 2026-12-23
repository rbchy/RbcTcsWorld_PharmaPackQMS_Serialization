package com.pharmapack.qms.workforce;

import java.time.LocalDate;

public record CrewAssignmentResponse(Long id, Long batchId, String batchNumber, String lineCode, String shiftCode,
                                     String shiftName, Long employeeId, String employeeCode, String employeeName,
                                     LocalDate workDate, String duty, Integer overtimeMinutes) {
    public static CrewAssignmentResponse from(CrewAssignment c) {
        return new CrewAssignmentResponse(c.getId(), c.getBatch().getId(), c.getBatch().getBatchNumber(),
                c.getLine().getLineCode(), c.getShift().getShiftCode(), c.getShift().getShiftName(),
                c.getEmployee().getId(), c.getEmployee().getEmployeeCode(), c.getEmployee().getFullName(),
                c.getWorkDate(), c.getDuty(), c.getOvertimeMinutes());
    }
}
