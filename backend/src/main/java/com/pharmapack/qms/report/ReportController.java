package com.pharmapack.qms.report;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

import static org.springframework.format.annotation.DateTimeFormat.ISO.DATE;

/** type: batches, yield, shippers or materials; the Excel endpoint also takes "all". */
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    static final MediaType XLSX = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ReportService service;

    public ReportController(ReportService service) { this.service = service; }

    @GetMapping("/{type}")
    public Report get(@PathVariable String type, @RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate from,
                      @RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate to) {
        return service.get(type, from, to);
    }

    @GetMapping("/{type}/excel")
    public ResponseEntity<byte[]> excel(@PathVariable String type, @RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate from,
                                        @RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate to) {
        byte[] file = service.excel(type, from, to);
        String name = "pharmapack-" + type + "-" + LocalDate.now() + ".xlsx";
        return ResponseEntity.ok().contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString()).body(file);
    }
}
