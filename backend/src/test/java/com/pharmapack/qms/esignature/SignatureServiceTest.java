package com.pharmapack.qms.esignature;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.server.ResponseStatusException;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SignatureServiceTest {

    private static final String SECRET = "Пароль+1 %";

    private final ElectronicSignatureRepository signatures = mock(ElectronicSignatureRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final AuditTrailService audit = mock(AuditTrailService.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final SignatureService service = new SignatureService(signatures, users, encoder, audit, mock(PlatformTransactionManager.class), request);
    private final User user = User.builder().id(1L).username("qa").fullName("QA").passwordHash(encoder.encode(SECRET)).build();

    @BeforeEach
    void setUp() {
        TestLogin.as(user, "QA");
        when(users.findById(1L)).thenReturn(Optional.of(user));
        when(signatures.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @AfterEach
    void tearDown() { TestLogin.clear(); }

    private void password(String p) { request.addHeader(SignatureService.PASSWORD_HEADER, URLEncoder.encode(p, StandardCharsets.UTF_8)); }

    @Test
    void theRightPasswordSigns() {
        password(SECRET);
        assertSame(user, service.sign("Batch", 7L, "RELEASE", "All checks pass").getUser());
        verifyNoInteractions(audit);
    }

    @Test
    void aWrongPasswordSignsNothingAndIsAudited() {
        password("guess");
        var refused = assertThrows(ResponseStatusException.class, () -> service.sign("Batch", 7L, "RELEASE", "x"));
        assertEquals(403, refused.getStatusCode().value());
        verify(signatures, never()).save(any());
        verify(audit).log("SIGNATURE_REFUSED", "User", 1L, "password", null, "Batch 7, RELEASE");
    }

    @Test
    void aSignatureNeedsAPassword() {
        assertThrows(IllegalArgumentException.class, () -> service.sign("Batch", 7L, "RELEASE", "x"));
        verify(signatures, never()).save(any());
    }
}
