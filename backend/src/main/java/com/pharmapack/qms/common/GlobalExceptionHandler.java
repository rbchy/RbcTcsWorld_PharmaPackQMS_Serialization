package com.pharmapack.qms.common; import org.springframework.http.*; import org.springframework.web.bind.annotation.*; import org.springframework.web.server.ResponseStatusException; import java.time.*; import java.util.*;
@RestControllerAdvice public class GlobalExceptionHandler { public record ApiError(String timestamp,int status,String error,String message){}
 @ExceptionHandler(IllegalArgumentException.class) ResponseEntity<ApiError> bad(IllegalArgumentException e){return ResponseEntity.badRequest().body(new ApiError(Instant.now().toString(),400,"BAD_REQUEST",e.getMessage()));}
 // Malformed JSON or an unknown enum value is the caller's mistake, not a server error.
 @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class) ResponseEntity<ApiError> unreadable(org.springframework.http.converter.HttpMessageNotReadableException e){return ResponseEntity.badRequest().body(new ApiError(Instant.now().toString(),400,"BAD_REQUEST","The request body is not valid: check field types and allowed values"));}
 // For example a date in the address that is not a date.
 @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class) ResponseEntity<ApiError> mismatch(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException e){return ResponseEntity.badRequest().body(new ApiError(Instant.now().toString(),400,"BAD_REQUEST","'"+e.getValue()+"' is not a valid value for "+e.getName()));}
 // For example deleting a product that has batches, or a code that exists already. The database message stays inside.
 @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class) ResponseEntity<ApiError> integrity(org.springframework.dao.DataIntegrityViolationException e){return ResponseEntity.status(409).body(new ApiError(Instant.now().toString(),409,"CONFLICT","Refused: the record is in use, the value exists already, or a required value is missing"));}
 // Respects the status/reason a controller (e.g. AuthController's login) deliberately chose, instead of
 // falling through to the generic 500 handler below - without this, "throw new ResponseStatusException(401, ...)"
 // was being reported to callers as a 500 Internal Server Error.
 @ExceptionHandler(ResponseStatusException.class) ResponseEntity<ApiError> statusEx(ResponseStatusException e){int code=e.getStatusCode().value(); return ResponseEntity.status(code).body(new ApiError(Instant.now().toString(),code,e.getStatusCode().toString(),e.getReason()));}
 @ExceptionHandler(Exception.class) ResponseEntity<ApiError> other(Exception e){return ResponseEntity.status(500).body(new ApiError(Instant.now().toString(),500,"INTERNAL_SERVER_ERROR",e.getMessage()));}
}
