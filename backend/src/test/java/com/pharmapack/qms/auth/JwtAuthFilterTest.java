package com.pharmapack.qms.auth;

import org.junit.jupiter.api.*;
import org.springframework.mock.web.*;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtAuthFilterTest {

    private final UserRepository users = mock(UserRepository.class);
    private final JwtService jwt = new JwtService("a-test-secret-that-is-long-enough-for-hs256", 60_000);
    private final JwtAuthFilter filter = new JwtAuthFilter(jwt, new CustomUserDetailsService(users));
    private final User user = User.builder().id(1L).username("lead").fullName("Lead").build();
    private String token;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        when(users.findByUsername("lead")).thenReturn(Optional.of(user));
        token = jwt.generateToken("lead", List.of(), 1L, 0);
    }

    @AfterEach
    void tearDown() { SecurityContextHolder.clearContext(); }

    private MockHttpServletResponse request(String path) throws Exception {
        var request = new MockHttpServletRequest("GET", path);
        request.addHeader("Authorization", "Bearer " + token);
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    private static boolean loggedIn() { return SecurityContextHolder.getContext().getAuthentication() != null; }

    @Test
    void aCurrentTokenLogsIn() throws Exception {
        request("/api/batches");
        assertTrue(loggedIn());
    }

    @Test
    void aDisabledUserIsOutAtOnce() throws Exception {
        user.setStatus("INACTIVE");
        request("/api/batches");
        assertFalse(loggedIn());
    }

    @Test
    void aTokenFromBeforeThePasswordChangeIsWorthless() throws Exception {
        user.setTokenVersion(1);
        request("/api/batches");
        assertFalse(loggedIn());
    }

    @Test
    void aTemporaryPasswordOpensOnlyTheChangeOfPassword() throws Exception {
        user.setMustChangePassword(true);
        assertEquals(403, request("/api/batches").getStatus());
        SecurityContextHolder.clearContext();
        assertEquals(200, request("/api/auth/change-password").getStatus());
        assertTrue(loggedIn());
    }
}
