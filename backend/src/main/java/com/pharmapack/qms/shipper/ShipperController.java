package com.pharmapack.qms.shipper;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Every call answers with the whole shipper log of the batch, so the screen always shows the next number. */
@RestController
@RequestMapping("/api/shipper-tracking")
public class ShipperController {

    private final ShipperService service;

    public ShipperController(ShipperService service) { this.service = service; }

    @GetMapping("/{batchId}")
    public ShipperTracking get(@PathVariable Long batchId) { return service.get(batchId); }

    @PutMapping("/{batchId}/plan")
    public ShipperTracking plan(@PathVariable Long batchId, @RequestBody ShipperService.PlanInput x) { return service.savePlan(batchId, x); }

    @PostMapping("/logs")
    @ResponseStatus(HttpStatus.CREATED)
    public ShipperTracking log(@RequestBody ShipperService.LogInput x) { return service.log(x); }

    @PostMapping("/logs/{id}/correction")
    public ShipperTracking correct(@PathVariable Long id, @RequestBody ShipperService.Correction x) { return service.correct(id, x); }
}
