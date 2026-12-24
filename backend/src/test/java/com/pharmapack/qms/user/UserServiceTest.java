package com.pharmapack.qms.user;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.user.UserService.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class UserServiceTest {

    private static final String TEMPORARY = "Temporary1", OWN = "MyOwnSecret2";

    private final UserRepository users = mock(UserRepository.class);
    private final RoleRepository roles = mock(RoleRepository.class);
    private final AuditTrailService audit = mock(AuditTrailService.class);
    private final LoginAttempts attempts = mock(LoginAttempts.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final UserService service = new UserService(users, roles, encoder, audit, attempts);

    private final Role adminRole = new Role(1L, "ADMIN", ""), qaRole = new Role(2L, "QA", "");
    private final User admin = User.builder().id(1L).username("admin").fullName("Admin").roles(new HashSet<>(Set.of(adminRole))).build();
    private final User colleague = User.builder().id(2L).username("colleague").fullName("Colleague").passwordHash(encoder.encode(TEMPORARY)).build();

    @BeforeEach
    void setUp() {
        TestLogin.as(admin, "ADMIN");
        when(users.findById(1L)).thenReturn(Optional.of(admin));
        when(users.findById(2L)).thenReturn(Optional.of(colleague));
        when(users.save(any())).thenAnswer(i -> i.getArgument(0));
        when(roles.findByNameIn(anyCollection())).thenAnswer(i -> {
            Collection<String> names = i.getArgument(0);
            return List.of(adminRole, qaRole).stream().filter(r -> names.contains(r.getName())).toList();
        });
    }

    @AfterEach
    void tearDown() { TestLogin.clear(); }

    private static void assertRefused(int code, Executable call) {
        assertEquals(code, assertThrows(ResponseStatusException.class, call).getStatusCode().value());
    }

    private static Create newUser(String username, String password, String... roles) {
        return new Create(username, "New", null, List.of(roles), password);
    }

    @Test
    void aNewUserGetsATemporaryPassword() {
        UserResponse u = service.create(newUser("new.user", TEMPORARY, "QA"));
        assertTrue(u.mustChangePassword());
        assertEquals(List.of("QA"), u.roles());
        verify(users).save(argThat(x -> encoder.matches(TEMPORARY, x.getPasswordHash())));
    }

    @Test
    void aUserNameIsUniqueAndARoleMustExist() {
        when(users.existsByUsernameIgnoreCase("Admin")).thenReturn(true);
        assertRefused(409, () -> service.create(newUser("Admin", TEMPORARY, "QA")));
        assertThrows(IllegalArgumentException.class, () -> service.create(newUser("someone", TEMPORARY, "BOSS")));
        assertThrows(IllegalArgumentException.class, () -> service.create(newUser("someone", TEMPORARY)));
        assertThrows(IllegalArgumentException.class, () -> service.create(newUser("a b", TEMPORARY, "QA")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Short1", "onlyletters", "1234567890", "someone1234", "a1aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})
    void aWeakPasswordIsRefused(String password) {
        assertThrows(IllegalArgumentException.class, () -> service.create(newUser("someone", password, "QA")));
        verify(users, never()).save(any());
    }

    @Test
    void disablingEndsTheSessions() {
        assertEquals("INACTIVE", service.status(2L, new Status("INACTIVE", "Left")).status());
        assertEquals(1, colleague.getTokenVersion());
        assertRefused(409, () -> service.status(2L, new Status("INACTIVE", "Again")));
    }

    @Test
    void administratorsCannotLockThemselvesOut() {
        assertRefused(409, () -> service.status(1L, new Status("INACTIVE", "Oops")));
        assertRefused(409, () -> service.update(1L, new Update("Admin", null, List.of("QA"))));
        assertRefused(409, () -> service.resetPassword(1L, new Reset(TEMPORARY)));
    }

    @Test
    void aRoleChangeIsAuditedWithBothValues() {
        colleague.setRoles(new HashSet<>(Set.of(qaRole)));
        service.update(2L, new Update("Colleague", null, List.of("QA", "ADMIN")));
        verify(audit).log("UPDATE", "User", 2L, "roles", "QA", "ADMIN, QA");
        verifyNoMoreInteractions(audit);
    }

    @Test
    void onlyAnAdministratorManagesUsers() {
        TestLogin.as(colleague, "QA");
        assertRefused(403, service::list);
        assertRefused(403, () -> service.create(newUser("someone", TEMPORARY, "QA")));
        assertRefused(403, () -> service.update(2L, new Update("Colleague", null, List.of("ADMIN"))));
        assertRefused(403, () -> service.resetPassword(1L, new Reset(TEMPORARY)));
        assertRefused(403, () -> service.status(1L, new Status("INACTIVE", "x")));
    }

    @Test
    void onlyALockedUserIsUnlocked() {
        assertRefused(409, () -> service.unlock(2L));
        when(attempts.clear(2L)).thenReturn(true);
        service.unlock(2L);
        verify(audit).log("USER_UNLOCKED", "User", 2L, null, null, null);
        TestLogin.as(colleague, "QA");
        assertRefused(403, () -> service.unlock(2L));
    }

    @Test
    void usersReplaceTheirOwnPassword() {
        colleague.setMustChangePassword(true);
        TestLogin.as(colleague, "QA");
        assertThrows(IllegalArgumentException.class, () -> service.changeOwnPassword("wrong", OWN));
        verify(attempts).failed(2L, "PASSWORD_REFUSED", "Change of password");
        assertThrows(IllegalArgumentException.class, () -> service.changeOwnPassword(TEMPORARY, TEMPORARY));
        service.changeOwnPassword(TEMPORARY, OWN);
        assertTrue(encoder.matches(OWN, colleague.getPasswordHash()));
        assertFalse(colleague.isMustChangePassword());
        assertEquals(1, colleague.getTokenVersion());
        verify(audit).log("PASSWORD_CHANGE", "User", 2L, null, null, null);
    }
}
