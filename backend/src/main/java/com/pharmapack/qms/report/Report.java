package com.pharmapack.qms.report;

import java.time.LocalDate;
import java.util.List;

/** One report as a table; the screen and the Excel file are both made from it. from and to are null when the period is open. */
public record Report(String title, String sheet, String dateBasis, LocalDate from, LocalDate to, List<Column> columns, List<List<Object>> rows) {

    public enum Kind { TEXT, NUMBER, PERCENT, DATE, DATETIME }

    public record Column(String name, Kind kind) {}
}
