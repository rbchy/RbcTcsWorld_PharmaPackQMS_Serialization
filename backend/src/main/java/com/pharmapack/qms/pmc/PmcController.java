package com.pharmapack.qms.pmc;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/pmc")
public class PmcController {

    private final PmcService pmc;

    public PmcController(PmcService pmc) { this.pmc = pmc; }

    @GetMapping("/lots")
    public List<PmcResponses.Lot> lots() { return pmc.lots(); }

    @PostMapping("/lots")
    @ResponseStatus(HttpStatus.CREATED)
    public PmcResponses.Lot receive(@RequestBody PmcService.Receive x) { return pmc.receive(x); }

    @GetMapping("/lots/{id}/inspections")
    public List<PmcResponses.Inspection> inspections(@PathVariable Long id) { return pmc.inspections(id); }

    @PostMapping("/lots/{id}/inspections")
    @ResponseStatus(HttpStatus.CREATED)
    public PmcResponses.Inspection inspect(@PathVariable Long id, @RequestBody PmcService.Inspect x) { return pmc.inspect(id, x); }

    @PostMapping("/lots/{id}/disposition")
    public PmcResponses.Lot dispose(@PathVariable Long id, @RequestBody PmcService.Disposition x) { return pmc.dispose(id, x); }

    @PostMapping("/lots/{id}/issue")
    @ResponseStatus(HttpStatus.CREATED)
    public PmcResponses.Movement issue(@PathVariable Long id, @RequestBody PmcService.Move x) { return pmc.issue(id, x); }

    @PostMapping("/lots/{id}/return")
    @ResponseStatus(HttpStatus.CREATED)
    public PmcResponses.Movement giveBack(@PathVariable Long id, @RequestBody PmcService.Move x) { return pmc.giveBack(id, x); }

    @PostMapping("/lots/{id}/reconcile")
    public PmcResponses.Reconciled reconcile(@PathVariable Long id, @RequestBody PmcService.Reconcile x) { return pmc.reconcile(id, x); }

    @GetMapping("/transactions")
    public List<PmcResponses.Movement> movements(@RequestParam(required = false) Long batchId) { return pmc.movements(batchId); }

    @GetMapping("/reconciliations")
    public List<PmcResponses.Reconciled> reconciliations(@RequestParam Long batchId) { return pmc.reconciliations(batchId); }
}
