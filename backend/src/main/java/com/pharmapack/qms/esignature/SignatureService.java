package com.pharmapack.qms.esignature;

import com.pharmapack.qms.auth.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

/**
 * Records an electronic signature for the authenticated user; the signer is never client-supplied. Every signature needs the
 * signer's password again, so an unattended screen cannot sign. All signed actions pass through here, and a refused signature
 * rolls the whole action back.
 */
@Service
public class SignatureService {

    /** The password, percent-encoded because a header holds only Latin letters. */
    public static final String PASSWORD_HEADER = "X-Signature-Password";

    private final ElectronicSignatureRepository signatures;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final LoginAttempts attempts;
    private final HttpServletRequest request;

    public SignatureService(ElectronicSignatureRepository signatures, UserRepository users, PasswordEncoder encoder, LoginAttempts attempts,
                            HttpServletRequest request) {
        this.signatures = signatures;
        this.users = users;
        this.encoder = encoder;
        this.attempts = attempts;
        this.request = request;
    }

    public ElectronicSignature sign(String entityName, Object entityId, String actionType, String reason) {
        Long userId = CurrentUser.id();
        if (userId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        User user = users.findById(userId).orElseThrow(() -> new IllegalArgumentException("User not found"));
        checkPassword(user, entityName + " " + entityId + ", " + actionType);
        ElectronicSignature e = new ElectronicSignature();
        e.setUser(user);
        e.setEntityName(entityName);
        e.setEntityId(String.valueOf(entityId));
        e.setActionType(actionType);
        e.setSignatureReason(reason);
        e.setSignedAt(LocalDateTime.now());
        return signatures.save(e);
    }

    private void checkPassword(User user, String action) {
        String header = request.getHeader(PASSWORD_HEADER);
        if (header == null || header.isEmpty()) throw new IllegalArgumentException("Enter your password to sign");
        attempts.requireUnlocked(user.getId());
        if (encoder.matches(URLDecoder.decode(header, StandardCharsets.UTF_8), user.getPasswordHash())) {
            attempts.clear(user.getId());
            return;
        }
        if (attempts.failed(user.getId(), "SIGNATURE_REFUSED", action)) attempts.requireUnlocked(user.getId());
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Wrong password; nothing was signed");
    }
}
