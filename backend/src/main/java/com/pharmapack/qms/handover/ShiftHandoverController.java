package com.pharmapack.qms.handover;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/shift-handovers")
public class ShiftHandoverController {

    private final ShiftHandoverService service;

    public ShiftHandoverController(ShiftHandoverService service) { this.service = service; }

    @GetMapping
    public List<ShiftHandoverResponse> list(@RequestParam(required = false) Long batchId) { return service.list(batchId); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ShiftHandoverResponse handOver(@RequestBody ShiftHandoverService.HandOver x) { return service.handOver(x); }

    @PostMapping("/{id}/accept")
    public ShiftHandoverResponse accept(@PathVariable Long id, @RequestBody ShiftHandoverService.Accept x) { return service.accept(id, x); }
}
