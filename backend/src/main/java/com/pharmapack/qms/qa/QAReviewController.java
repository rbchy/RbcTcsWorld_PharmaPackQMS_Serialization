package com.pharmapack.qms.qa; import com.pharmapack.qms.audit.AuditTrailService; import com.pharmapack.qms.batch.*; import org.springframework.http.*; import org.springframework.web.bind.annotation.*; import com.pharmapack.qms.auth.CurrentUser; import com.pharmapack.qms.common.Checks; import java.time.*; import java.util.*;
@RestController @RequestMapping("/api/qa-reviews") public class QAReviewController { final QAReviewRepository rr; final BatchRepository br; final AuditTrailService at; public QAReviewController(QAReviewRepository r,BatchRepository b,AuditTrailService a){rr=r;br=b;at=a;} @GetMapping public List<QAReviewResponse> list(){return rr.findAll().stream().map(this::dto).toList();} public record Create(Long batchId,String reviewType,String decision,String comments){}
 @PostMapping @ResponseStatus(HttpStatus.CREATED) public QAReviewResponse create(@RequestBody Create x){
  String type=Checks.oneOf(x.reviewType(),"reviewType","IPQC","FINAL","LINE_CLEARANCE"),decision=x.decision()==null?"PENDING":Checks.oneOf(x.decision(),"decision","PASS","FAIL","PENDING");
  // The release of a batch rests on its FINAL review, so an inspector records in-process reviews only.
  if(!"IPQC".equals(type))CurrentUser.requireAnyRole("QA","ADMIN");
  QAReview q=new QAReview();q.setBatch(br.findById(Checks.required(x.batchId(),"batchId")).orElseThrow(()->new IllegalArgumentException("Batch not found")));q.setReviewerId(CurrentUser.id());q.setReviewType(type);q.setDecision(decision);q.setComments(x.comments());q.setReviewDate(LocalDateTime.now());QAReview saved=rr.save(q);at.log("CREATE","QAReview",saved.getId(),"decision",null,saved.getDecision());return dto(rr.findById(saved.getId()).orElseThrow());}
 QAReviewResponse dto(QAReview q){return QAReviewResponse.from(q);}
}
