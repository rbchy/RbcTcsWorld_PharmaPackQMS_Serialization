package com.pharmapack.qms.auth;

import com.pharmapack.qms.audit.AuditTrailService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Locks a user for a while after repeated wrong passwords, wherever the password is asked: login, signature, change of
 * password. The lock ends by itself, so nobody can shut out the only administrator for good.
 */
@Service
public class LoginAttempts {

    private final LoginLockRepository locks;
    private final AuditTrailService audit;
    private final int maxFailures;
    private final int lockMinutes;

    public LoginAttempts(LoginLockRepository locks, AuditTrailService audit, @Value("${pharmapack.login.max-failures}") int maxFailures,
                         @Value("${pharmapack.login.lock-minutes}") int lockMinutes) {
        this.locks = locks;
        this.audit = audit;
        this.maxFailures = maxFailures;
        this.lockMinutes = lockMinutes;
    }

    /** Refuses with 423 while the user is locked, also when the password is right. */
    @Transactional(readOnly = true)
    public void requireUnlocked(Long userId) {
        locks.findById(userId).map(LoginLock::getLockedUntil).filter(t -> t.isAfter(LocalDateTime.now())).ifPresent(t -> { throw locked(t); });
    }

    /** Has its own transaction, so the attempt counts although the refused action is rolled back. Returns whether the user is locked now. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean failed(Long userId, String action, String detail) {
        LoginLock l = locks.findForUpdate(userId).orElseGet(() -> new LoginLock(userId));
        l.setFailed(l.getFailed() + 1);
        audit.log(action, "User", userId, "password", null, detail);
        boolean lock = l.getFailed() >= maxFailures;
        if (lock) {
            l.setFailed(0);
            l.setLockedUntil(LocalDateTime.now().plusMinutes(lockMinutes));
            audit.log("USER_LOCKED", "User", userId, "lockedUntil", null, maxFailures + " wrong passwords; locked for " + lockMinutes + " minutes");
        }
        locks.save(l);
        return lock;
    }

    /** After the right password, an unlock or a new password. Returns whether the user was locked. */
    @Transactional
    public boolean clear(Long userId) {
        LoginLock l = locks.findById(userId).orElse(null);
        if (l == null || l.getFailed() == 0 && l.getLockedUntil() == null) return false;
        boolean wasLocked = l.getLockedUntil() != null && l.getLockedUntil().isAfter(LocalDateTime.now());
        l.setFailed(0);
        l.setLockedUntil(null);
        locks.save(l);
        return wasLocked;
    }

    /** Users that are locked at this moment, with the end of the lock. */
    @Transactional(readOnly = true)
    public Map<Long, LocalDateTime> locked() {
        Map<Long, LocalDateTime> now = new HashMap<>();
        locks.findAll().stream().filter(l -> l.getLockedUntil() != null && l.getLockedUntil().isAfter(LocalDateTime.now()))
                .forEach(l -> now.put(l.getUserId(), l.getLockedUntil()));
        return now;
    }

    private static ResponseStatusException locked(LocalDateTime until) {
        long minutes = Math.max(1, Duration.between(LocalDateTime.now(), until).plusSeconds(59).toMinutes());
        return new ResponseStatusException(HttpStatus.LOCKED, "Too many wrong passwords. Try again in " + minutes
                + (minutes == 1 ? " minute" : " minutes") + ", or ask an administrator to unlock you.");
    }
}
