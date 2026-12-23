package com.pharmapack.qms.qa; import java.time.LocalDateTime;
public record QAReviewResponse(Long id,Long batchId,String batchNumber,String productCode,String productName,Long reviewerId,String reviewType,String decision,LocalDateTime reviewDate,String comments){
 /** Reads lazy references: call it inside a transaction or with them already fetched. */
 public static QAReviewResponse from(QAReview q) {
  var b=q.getBatch();
  return new QAReviewResponse(q.getId(),b.getId(),b.getBatchNumber(),b.getProduct().getProductCode(),b.getProduct().getProductName(),q.getReviewerId(),q.getReviewType(),q.getDecision(),q.getReviewDate(),q.getComments());
 }
}
