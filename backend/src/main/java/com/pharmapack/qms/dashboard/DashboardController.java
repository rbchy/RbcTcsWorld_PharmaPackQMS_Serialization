package com.pharmapack.qms.dashboard;

import com.pharmapack.qms.aql.AqlInspectionRepository;
import com.pharmapack.qms.batch.*;
import com.pharmapack.qms.capa.CapaRepository;
import com.pharmapack.qms.deviation.DeviationRepository;
import com.pharmapack.qms.pmc.*;
import com.pharmapack.qms.production.ProductionEntryRepository;
import com.pharmapack.qms.serialization.SerializedUnitRepository;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/** Plant-wide KPIs. A percentage is null while there is nothing to measure, never 0 %. */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final BatchRepository batches;
    private final MaterialLotRepository lots;
    private final DeviationRepository deviations;
    private final CapaRepository capas;
    private final ProductionEntryRepository entries;
    private final AqlInspectionRepository aql;
    private final SerializedUnitRepository units;

    public DashboardController(BatchRepository batches, MaterialLotRepository lots, DeviationRepository deviations,
                               CapaRepository capas, ProductionEntryRepository entries, AqlInspectionRepository aql,
                               SerializedUnitRepository units) {
        this.batches = batches;
        this.lots = lots;
        this.deviations = deviations;
        this.capas = capas;
        this.entries = entries;
        this.aql = aql;
        this.units = units;
    }

    public record Dashboard(Map<BatchStatus, Long> batchesByStatus, long lotsInQuarantine, long openDeviations,
                            long overdueCapa, BigDecimal goodYieldPercent, BigDecimal aqlAcceptPercent, long commissionedSerials) {}

    @GetMapping
    public Dashboard get() {
        Map<BatchStatus, Long> byStatus = new EnumMap<>(BatchStatus.class);
        for (BatchStatus s : BatchStatus.values()) byStatus.put(s, batches.countByBatchStatus(s));
        return new Dashboard(byStatus, lots.countByStatus(LotStatus.QUARANTINE), deviations.countByStatusNot("CLOSED"),
                capas.countByStatusNotAndDueDateBefore("CLOSED", LocalDate.now()),
                percent(entries.totalGood(), entries.totalProduced()),
                percent(BigDecimal.valueOf(aql.countByResult("ACCEPT")), BigDecimal.valueOf(aql.count())),
                units.countByStatusIn(List.of("COMMISSIONED", "AGGREGATED")));
    }

    static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        return whole.signum() == 0 ? null : part.multiply(BigDecimal.valueOf(100)).divide(whole, 1, RoundingMode.HALF_UP);
    }
}
