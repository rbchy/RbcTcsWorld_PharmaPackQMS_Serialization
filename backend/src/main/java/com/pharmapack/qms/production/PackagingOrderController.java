package com.pharmapack.qms.production;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.batch.BatchRepository;
import com.pharmapack.qms.master.LineRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static com.pharmapack.qms.common.Checks.positive;
import static com.pharmapack.qms.common.Checks.required;

@RestController
@RequestMapping("/api/packaging-orders")
public class PackagingOrderController {

    private final PackagingOrderRepository orders;
    private final BatchRepository batches;
    private final LineRepository lines;
    private final AuditTrailService audit;

    public PackagingOrderController(PackagingOrderRepository orders, BatchRepository batches, LineRepository lines, AuditTrailService audit) {
        this.orders = orders;
        this.batches = batches;
        this.lines = lines;
        this.audit = audit;
    }

    public record Create(String orderNumber, Long batchId, Long lineId, BigDecimal plannedQuantity,
                         LocalDateTime scheduledStart, LocalDateTime scheduledEnd) {}

    @GetMapping
    @Transactional(readOnly = true)
    public List<PackagingOrderResponse> list() {
        return orders.findAllByOrderByIdDesc().stream().map(PackagingOrderResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public PackagingOrderResponse create(@RequestBody Create x) {
        required(x.orderNumber(), "orderNumber");
        positive(x.plannedQuantity(), "plannedQuantity");
        if (orders.existsByOrderNumber(x.orderNumber())) throw new IllegalArgumentException("Duplicate order number");
        var batch = batches.findById(required(x.batchId(), "batchId")).orElseThrow(() -> new IllegalArgumentException("Batch not found"));
        var line = lines.findById(required(x.lineId(), "lineId")).orElseThrow(() -> new IllegalArgumentException("Packaging line not found"));
        if (x.plannedQuantity().compareTo(batch.getLotSize()) > 0) {
            throw new IllegalArgumentException("plannedQuantity cannot exceed the batch lot size");
        }
        if (x.scheduledStart() != null && x.scheduledEnd() != null && x.scheduledEnd().isBefore(x.scheduledStart())) {
            throw new IllegalArgumentException("scheduledEnd cannot be before scheduledStart");
        }
        PackagingOrder saved = orders.save(PackagingOrder.builder().orderNumber(x.orderNumber()).batch(batch).line(line)
                .plannedQuantity(x.plannedQuantity()).scheduledStart(x.scheduledStart()).scheduledEnd(x.scheduledEnd()).build());
        audit.log("CREATE", "PackagingOrder", saved.getId(), "orderNumber", null, saved.getOrderNumber());
        return PackagingOrderResponse.from(saved);
    }
}
