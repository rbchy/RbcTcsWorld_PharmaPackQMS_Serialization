package com.pharmapack.qms.demo;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/demo")
public class DemoController {

    private final DemoBatchService service;

    public DemoController(DemoBatchService service) { this.service = service; }

    public record Status(boolean enabled) {}
    public record Create(boolean release) {}

    @GetMapping
    public Status status() { return new Status(service.enabled()); }

    /** One at a time: two demos in the same moment would create the same demo people and the same batch number. */
    @PostMapping("/batch")
    @ResponseStatus(HttpStatus.CREATED)
    public synchronized DemoBatchService.Result create(@RequestBody Create x) { return service.create(x.release()); }
}
