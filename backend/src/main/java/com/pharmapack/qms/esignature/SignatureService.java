package com.pharmapack.qms.esignature;

import com.pharmapack.qms.auth.CurrentUser;
import com.pharmapack.qms.auth.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

/** Records an electronic signature for the authenticated user; the signer is never client-supplied. */
@Service
public class SignatureService {

    private final ElectronicSignatureRepository signatures;
    private final UserRepository users;

    public SignatureService(ElectronicSignatureRepository signatures, UserRepository users) {
        this.signatures = signatures;
        this.users = users;
    }

    public ElectronicSignature sign(String entityName, Object entityId, String actionType, String reason) {
        Long userId = CurrentUser.id();
        if (userId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        ElectronicSignature e = new ElectronicSignature();
        e.setUser(users.findById(userId).orElseThrow(() -> new IllegalArgumentException("User not found")));
        e.setEntityName(entityName);
        e.setEntityId(String.valueOf(entityId));
        e.setActionType(actionType);
        e.setSignatureReason(reason);
        e.setSignedAt(LocalDateTime.now());
        return signatures.save(e);
    }
}
