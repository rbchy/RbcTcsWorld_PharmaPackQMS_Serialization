package com.pharmapack.qms.auth;

import com.pharmapack.qms.audit.AuditTrailService;
import org.junit.jupiter.api.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Three wrong passwords lock for 15 minutes. */
class LoginAttemptsTest {

    private final LoginLockRepository locks = mock(LoginLockRepository.class);
    private final AuditTrailService audit = mock(AuditTrailService.class);
    private final LoginAttempts attempts = new LoginAttempts(locks, audit, 3, 15);
    private LoginLock row;

    @BeforeEach
    void setUp() {
        when(locks.findById(1L)).thenAnswer(i -> Optional.ofNullable(row));
        when(locks.findForUpdate(1L)).thenAnswer(i -> Optional.ofNullable(row));
        when(locks.save(any())).thenAnswer(i -> row = i.getArgument(0));
    }

    private boolean fail() { return attempts.failed(1L, "LOGIN_FAILED", null); }

    @Test
    void theThirdWrongPasswordLocks() {
        assertFalse(fail());
        assertFalse(fail());
        assertDoesNotThrow(() -> attempts.requireUnlocked(1L));
        assertTrue(fail());
        var refused = assertThrows(ResponseStatusException.class, () -> attempts.requireUnlocked(1L));
        assertEquals(423, refused.getStatusCode().value());
        assertTrue(refused.getReason().contains("in 15 minutes"));
        verify(audit, times(3)).log("LOGIN_FAILED", "User", 1L, "password", null, null);
        verify(audit).log(eq("USER_LOCKED"), eq("User"), eq(1L), any(), any(), any());
    }

    @Test
    void aRightPasswordStartsTheCountAgain() {
        fail();
        fail();
        assertFalse(attempts.clear(1L));
        assertFalse(fail());
        assertFalse(fail());
    }

    @Test
    void theLockEndsByItself() {
        fail();
        fail();
        fail();
        row.setLockedUntil(LocalDateTime.now().minusSeconds(1));
        assertDoesNotThrow(() -> attempts.requireUnlocked(1L));
        assertFalse(fail(), "Counting starts again after a lock");
    }

    @Test
    void clearingALockUnlocks() {
        fail();
        fail();
        fail();
        assertTrue(attempts.clear(1L));
        assertDoesNotThrow(() -> attempts.requireUnlocked(1L));
    }
}
