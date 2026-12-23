package com.pharmapack.qms.clearance;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/line-clearances")
public class LineClearanceController {

    private final LineClearanceService service;

    public LineClearanceController(LineClearanceService service) { this.service = service; }

    public record Item(ClearanceCheckItem code, String description) {}

    /** The items to answer, in order. */
    @GetMapping("/checklist")
    public List<Item> checklist() {
        return Arrays.stream(ClearanceCheckItem.values()).map(i -> new Item(i, i.description())).toList();
    }

    @GetMapping
    public List<LineClearanceResponse> list(@RequestParam(required = false) Long batchId) { return service.list(batchId); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LineClearanceResponse perform(@RequestBody LineClearanceService.Perform x) { return service.perform(x); }

    @PostMapping("/{id}/decision")
    public LineClearanceResponse decide(@PathVariable Long id, @RequestBody LineClearanceService.Decide x) { return service.decide(id, x); }
}
