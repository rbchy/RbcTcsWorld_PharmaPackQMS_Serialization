package com.pharmapack.qms.production; import java.time.LocalDateTime;
public record ProductionRunResponse(Long id,Long batchId,String batchNumber,String productCode,String productName,Long lineId,String lineCode,String lineName,Long equipmentId,String equipmentCode,String equipmentName,LocalDateTime startedAt,LocalDateTime endedAt,String status,boolean ipcRequired){
 /** Reads lazy references: call it inside a transaction or with them already fetched. */
 public static ProductionRunResponse from(ProductionRun r) {
  var b=r.getBatch();
  var l=r.getLine();
  var eq=r.getEquipment();
  return new ProductionRunResponse(r.getId(),b==null?null:b.getId(),b==null?null:b.getBatchNumber(),b==null?null:b.getProduct().getProductCode(),b==null?null:b.getProduct().getProductName(),l==null?null:l.getId(),l==null?null:l.getLineCode(),l==null?null:l.getLineName(),eq==null?null:eq.getId(),eq==null?null:eq.getEquipmentCode(),eq==null?null:eq.getEquipmentName(),r.getStartedAt(),r.getEndedAt(),r.getStatus(),r.isIpcRequired());
 }
}
