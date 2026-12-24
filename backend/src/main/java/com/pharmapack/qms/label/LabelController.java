package com.pharmapack.qms.label;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/labels")
public class LabelController {

    private final LabelService service;

    public LabelController(LabelService service) { this.service = service; }

    @GetMapping("/{batchId}")
    public BatchLabels get(@PathVariable Long batchId) { return service.get(batchId); }

    @PostMapping("/{batchId}/shippers")
    @ResponseStatus(HttpStatus.CREATED)
    public BatchLabels.Job shippers(@PathVariable Long batchId, @RequestBody LabelService.ShipperLabels x) { return service.printShippers(batchId, x); }

    @PostMapping("/{batchId}/pallets")
    @ResponseStatus(HttpStatus.CREATED)
    public BatchLabels pallet(@PathVariable Long batchId, @RequestBody LabelService.PalletInput x) { return service.createPallet(batchId, x); }

    @PostMapping("/pallets/{id}/correction")
    public BatchLabels correct(@PathVariable Long id, @RequestBody LabelService.PalletInput x) { return service.correctPallet(id, x); }

    @PostMapping("/pallets/{id}/print")
    @ResponseStatus(HttpStatus.CREATED)
    public BatchLabels.Job palletLabel(@PathVariable Long id, @RequestBody LabelService.PalletLabel x) { return service.printPallet(id, x); }

    @GetMapping("/scan/{code}")
    public BatchLabels.Scan scan(@PathVariable String code) { return service.scan(code); }
}
