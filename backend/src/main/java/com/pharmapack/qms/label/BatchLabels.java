package com.pharmapack.qms.label;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Pallets and labels of one batch. unitsPerShipper and the numbers are null while the batch has no packing plan. */
public record BatchLabels(Long batchId, Long unitsPerShipper, Long nextShipperLabel, Long lastPlannedShipper, Long nextPalletFirst,
                          Long lastPackedShipper, long goodShippers, long palletisedShippers, List<PalletRow> pallets, List<Print> prints) {

    public record PalletRow(Long id, int palletNumber, long firstShipper, long lastShipper, int voided, long shippers, long units,
                            boolean labelled, String createdBy, LocalDateTime createdAt) {}

    public record Print(Long id, LabelPrint.Type type, long firstNumber, long lastNumber, long unitsEach, int copies, boolean reprint,
                        String reason, String printedBy, LocalDateTime printedAt) {}

    /** What is printed on one label. of: the planned number of the last shipper; first, last and shippers only on a pallet label. */
    public record Label(LabelPrint.Type type, String code, long number, Long of, Long firstShipper, Long lastShipper, Long shippers, long units,
                        String batchNumber, String productCode, String productName, String strength, LocalDate manufacturingDate, LocalDate expiryDate) {}

    public record Job(List<Label> labels, int copies, BatchLabels state) {}

    /** Answer to a scanned barcode; palletNumber is null while the shipper is on no pallet. */
    public record Scan(LabelPrint.Type type, long number, Long batchId, String batchNumber, String productName, String batchStatus,
                       boolean packed, Integer palletNumber, int timesPrinted, LocalDateTime lastPrintedAt) {}
}
