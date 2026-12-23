package com.pharmapack.qms.deviation; import java.time.LocalDateTime;
public record DeviationResponse(Long id,String deviationNumber,Long batchId,String batchNumber,String productCode,String productName,String title,String description,String severity,String status,Long openedBy,LocalDateTime openedAt,LocalDateTime closedAt){
 /** Reads lazy references: call it inside a transaction or with them already fetched. */
 public static DeviationResponse from(Deviation d) {
  var b=d.getBatch();
  return new DeviationResponse(d.getId(),d.getDeviationNumber(),b==null?null:b.getId(),b==null?null:b.getBatchNumber(),b==null?null:b.getProduct().getProductCode(),b==null?null:b.getProduct().getProductName(),d.getTitle(),d.getDescription(),d.getSeverity(),d.getStatus(),d.getOpenedBy(),d.getOpenedAt(),d.getClosedAt());
 }
}
