package com.pharmapack.qms.report;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/** The reports of the Reports Centre, in the order of the sheets of the combined workbook. */
public enum ReportType {
    BATCHES("Batch report", "Batches", "manufacturing date"),
    YIELD("Yield report", "Yield", "lot closing date"),
    SHIPPERS("Shipper report", "Shippers", "work date"),
    MATERIALS("Material report", "Materials", "date first issued");

    final String title;
    final String sheet;
    /** The date that the period of the report is compared with. */
    final String dateBasis;

    ReportType(String title, String sheet, String dateBasis) {
        this.title = title;
        this.sheet = sheet;
        this.dateBasis = dateBasis;
    }

    static ReportType of(String name) {
        return Arrays.stream(values()).filter(t -> t.slug().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown report '" + name + "'; use one of: "
                        + Arrays.stream(values()).map(ReportType::slug).collect(Collectors.joining(", "))));
    }

    String slug() { return name().toLowerCase(Locale.ROOT); }
}
