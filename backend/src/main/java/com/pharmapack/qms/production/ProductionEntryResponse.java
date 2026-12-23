package com.pharmapack.qms.production; import java.math.BigDecimal; import java.time.LocalDateTime;
public record ProductionEntryResponse(Long id,Long productionRunId,Long batchId,String batchNumber,LocalDateTime entryTime,BigDecimal quantityProduced,BigDecimal quantityGood,BigDecimal quantityReject,Long operatorId,String remarks){
 /** Reads lazy references: call it inside a transaction or with them already fetched. */
 public static ProductionEntryResponse from(ProductionEntry e) {
  var r=e.getProductionRun();
  var b=r==null?null:r.getBatch();
  return new ProductionEntryResponse(e.getId(),r==null?null:r.getId(),b==null?null:b.getId(),b==null?null:b.getBatchNumber(),e.getEntryTime(),e.getQuantityProduced(),e.getQuantityGood(),e.getQuantityReject(),e.getOperatorId(),e.getRemarks());
 }
}
