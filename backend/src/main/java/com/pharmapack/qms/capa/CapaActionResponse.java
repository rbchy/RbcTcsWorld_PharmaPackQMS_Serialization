package com.pharmapack.qms.capa; import java.time.LocalDate;
public record CapaActionResponse(Long id,Long deviationId,String deviationNumber,Long batchId,String batchNumber,String productCode,String productName,String actionType,String actionDescription,Long ownerId,LocalDate dueDate,LocalDate completedDate,String status,String effectivenessResult){
 /** Reads lazy references: call it inside a transaction or with them already fetched. */
 public static CapaActionResponse from(CapaAction c) {
  var dv=c.getDeviation();
  var b=dv==null?null:dv.getBatch();
  return new CapaActionResponse(c.getId(),dv==null?null:dv.getId(),dv==null?null:dv.getDeviationNumber(),b==null?null:b.getId(),b==null?null:b.getBatchNumber(),b==null?null:b.getProduct().getProductCode(),b==null?null:b.getProduct().getProductName(),c.getActionType(),c.getActionDescription(),c.getOwnerId(),c.getDueDate(),c.getCompletedDate(),c.getStatus(),c.getEffectivenessResult());
 }
}
