package com.pharmapack.qms.reconciliation; import java.math.BigDecimal; import java.time.LocalDateTime;
public record ReconciliationResponse(Long id,Long batchId,String batchNumber,String productCode,String productName,BigDecimal startingQuantity,BigDecimal goodQuantity,BigDecimal rejectQuantity,BigDecimal unusedQuantity,BigDecimal reconciledQuantity,BigDecimal variance,String status,LocalDateTime calculatedAt,Long calculatedBy,String remarks){
 /** Reads lazy references: call it inside a transaction or with them already fetched. */
 public static ReconciliationResponse from(Reconciliation q) {
  var b=q.getBatch();
  return new ReconciliationResponse(q.getId(),b.getId(),b.getBatchNumber(),b.getProduct().getProductCode(),b.getProduct().getProductName(),q.getStartingQuantity(),q.getGoodQuantity(),q.getRejectQuantity(),q.getUnusedQuantity(),q.getReconciledQuantity(),q.getVariance(),q.getStatus(),q.getCalculatedAt(),q.getCalculatedBy(),q.getRemarks());
 }
}
