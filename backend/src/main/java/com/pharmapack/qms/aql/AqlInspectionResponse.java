package com.pharmapack.qms.aql; import java.time.LocalDateTime;
public record AqlInspectionResponse(Long id,Long batchId,String batchNumber,String productCode,String productName,Long planId,String planCode,Long inspectorId,LocalDateTime inspectionTime,Integer sampleSize,Integer defectsFound,String result,String remarks){
 /** Reads lazy references: call it inside a transaction or with them already fetched. */
 public static AqlInspectionResponse from(AqlInspection a) {
  var b=a.getBatch();
  var p=a.getAqlPlan();
  return new AqlInspectionResponse(a.getId(),b.getId(),b.getBatchNumber(),b.getProduct().getProductCode(),b.getProduct().getProductName(),p.getId(),p.getPlanCode(),a.getInspectorId(),a.getInspectionTime(),a.getSampleSize(),a.getDefectsFound(),a.getResult(),a.getRemarks());
 }
}
