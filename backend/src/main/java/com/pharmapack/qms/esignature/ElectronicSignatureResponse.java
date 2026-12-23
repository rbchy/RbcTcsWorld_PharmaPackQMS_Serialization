package com.pharmapack.qms.esignature; import java.time.LocalDateTime;
public record ElectronicSignatureResponse(Long id,Long userId,String username,String fullName,String entityName,String entityId,String actionType,LocalDateTime signedAt,String signatureReason){
 /** Reads lazy references: call it inside a transaction or with them already fetched. */
 public static ElectronicSignatureResponse from(ElectronicSignature e) {
  var u=e.getUser();
  return new ElectronicSignatureResponse(e.getId(),u.getId(),u.getUsername(),u.getFullName(),e.getEntityName(),e.getEntityId(),e.getActionType(),e.getSignedAt(),e.getSignatureReason());
 }
}
