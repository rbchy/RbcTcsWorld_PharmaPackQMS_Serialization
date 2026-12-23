package com.pharmapack.qms.batchrecord;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/batch-records")
public class BatchRecordController {

    private final BatchRecordService records;

    public BatchRecordController(BatchRecordService records) { this.records = records; }

    public record Release(String reason) {}

    @GetMapping("/{batchId}")
    public BatchRecord get(@PathVariable Long batchId) { return records.get(batchId); }

    @PostMapping("/{batchId}/release")
    public BatchRecord release(@PathVariable Long batchId, @RequestBody Release x) { return records.release(batchId, x.reason()); }
}
