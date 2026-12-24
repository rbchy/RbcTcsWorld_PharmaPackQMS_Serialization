package com.pharmapack.qms.ipc;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/in-process-checks")
public class InProcessCheckController {

    private final InProcessCheckService service;

    public InProcessCheckController(InProcessCheckService service) { this.service = service; }

    @GetMapping
    public List<InProcessCheckResponse> list(@RequestParam(required = false) Long batchId) { return service.list(batchId); }

    @GetMapping("/due")
    public List<InProcessCheckService.Due> due() { return service.due(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InProcessCheckResponse record(@RequestBody InProcessCheckService.Record x) { return service.record(x); }
}
