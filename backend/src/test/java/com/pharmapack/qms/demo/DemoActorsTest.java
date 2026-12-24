package com.pharmapack.qms.demo;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.demo.DemoActors.Actor;
import com.pharmapack.qms.esignature.*;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.context.request.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DemoActorsTest {

    private final UserRepository users = mock(UserRepository.class);
    private final RoleRepository roles = mock(RoleRepository.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final DemoActors actors = new DemoActors(users, roles, encoder, mock(AuditTrailService.class));
    private final User admin = User.builder().id(1L).username("admin").fullName("Admin").build();
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @BeforeEach
    void setUp() {
        TestLogin.as(admin, "ADMIN");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        when(roles.findByNameIn(any())).thenReturn(List.of(new Role(2L, "QA", "")));
        when(users.save(any())).thenAnswer(i -> { User u = i.getArgument(0); u.setId(9L); return u; });
    }

    @AfterEach
    void tearDown() {
        TestLogin.clear();
        RequestContextHolder.resetRequestAttributes();
    }

    private static String header() {
        return ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest().getHeader(SignatureService.PASSWORD_HEADER);
    }

    @Test
    void anActorCannotLogInButPassesTheSignatureCheck() {
        Actor qa = actors.prepare("demo.qa", "Demo QA", "QA");
        assertEquals("INACTIVE", qa.user().getStatus());
        actors.as(qa, () -> {
            assertEquals(9L, CurrentUser.id());
            CurrentUser.requireAnyRole("QA");
            assertTrue(encoder.matches(header(), qa.user().getPasswordHash()));
            return null;
        });
    }

    @Test
    void theCallerGetsTheRequestBackAlsoAfterAnError() {
        Actor qa = actors.prepare("demo.qa", "Demo QA", "QA");
        assertThrows(IllegalStateException.class, () -> actors.as(qa, () -> { throw new IllegalStateException("broken rule"); }));
        assertEquals(1L, CurrentUser.id());
        assertNull(header());
    }

    @Test
    void everyDemoHasNewPasswords() {
        assertNotEquals(actors.prepare("demo.qa", "Demo QA", "QA").password(), actors.prepare("demo.qa", "Demo QA", "QA").password());
    }

    @Test
    void aRealUserIsNeverTakenOver() {
        User real = User.builder().id(5L).username("demo.qa").fullName("Real").email("real@example.com").passwordHash("own").build();
        when(users.findByUsername("demo.qa")).thenReturn(Optional.of(real));
        assertThrows(ResponseStatusException.class, () -> actors.prepare("demo.qa", "Demo QA", "QA"));
        assertEquals("own", real.getPasswordHash());
        verify(users, never()).save(any());
    }
}
