package com.pharmapack.qms.production;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/production")
public class ProductionController {

    private final ProductionService production;

    public ProductionController(ProductionService production) { this.production = production; }

    @GetMapping("/runs")
    public List<ProductionRunResponse> runs() { return production.runs(); }

    @PostMapping("/runs")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductionRunResponse start(@RequestBody ProductionService.RunCreate x) { return production.start(x); }

    @PostMapping("/runs/{id}/finish")
    public ProductionRunResponse finish(@PathVariable Long id, @RequestBody ProductionService.Finish x) { return production.finish(id, x); }

    @GetMapping("/runs/{id}/entries")
    public List<ProductionEntryResponse> entries(@PathVariable Long id) { return production.entries(id); }

    @PostMapping("/entries")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductionEntryResponse record(@RequestBody ProductionService.EntryCreate x) { return production.record(x); }
}
