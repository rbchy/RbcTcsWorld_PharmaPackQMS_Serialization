package com.pharmapack.qms.auth;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

/** Puts a caller with the given role into the security context, as the JWT filter does for a real request. */
public final class TestLogin {
    private TestLogin() {}

    public static void as(String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "test-user", "n/a", AuthorityUtils.createAuthorityList("ROLE_" + role)));
    }

    public static void clear() { SecurityContextHolder.clearContext(); }
}
