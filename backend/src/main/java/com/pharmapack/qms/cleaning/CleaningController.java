package com.pharmapack.qms.cleaning;

import com.pharmapack.qms.master.PackagingLine;
import com.pharmapack.qms.product.Product;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class CleaningController {

    private final CleaningService cleaning;
    private final ContainmentService containment;

    public CleaningController(CleaningService cleaning, ContainmentService containment) {
        this.cleaning = cleaning;
        this.containment = containment;
    }

    @GetMapping("/cleanings")
    public List<CleaningResponse> list() { return cleaning.list(); }

    @PostMapping("/cleanings")
    @ResponseStatus(HttpStatus.CREATED)
    public CleaningResponse record(@RequestBody CleaningService.Clean x) { return cleaning.record(x); }

    @PostMapping("/cleanings/{id}/verification")
    public CleaningResponse verify(@PathVariable Long id, @RequestBody CleaningService.Verify x) { return cleaning.verify(id, x); }

    @PutMapping("/products/{id}/oeb")
    public Product classify(@PathVariable Long id, @RequestBody ContainmentService.Oeb x) { return containment.classify(id, x); }

    @PutMapping("/master/lines/{id}/max-oeb")
    public PackagingLine approveLine(@PathVariable Long id, @RequestBody ContainmentService.Oeb x) { return containment.approveLine(id, x); }
}
