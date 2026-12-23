package com.pharmapack.qms.closing;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/lot-closings")
public class LotClosingController {

    private final LotClosingService service;

    public LotClosingController(LotClosingService service) { this.service = service; }

    @GetMapping("/{batchId}")
    public LotClosingResponse get(@PathVariable Long batchId) { return service.get(batchId); }

    @PostMapping("/{batchId}/close")
    public LotClosingResponse close(@PathVariable Long batchId, @RequestBody LotClosingService.Close x) { return service.close(batchId, x); }

    @PostMapping("/{batchId}/reopen")
    public LotClosingResponse reopen(@PathVariable Long batchId, @RequestBody LotClosingService.Reopen x) { return service.reopen(batchId, x); }
}
