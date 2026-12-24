package com.pharmapack.qms.auth;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;

/** Small helper so other modules (audit trail, e-signatures) can read who is making the
 * current request without each duplicating the SecurityContext cast. */
public final class CurrentUser {

    private CurrentUser() {}

    public static String username() {
        var a = SecurityContextHolder.getContext().getAuthentication();
        return a == null ? "system" : a.getName();
    }

    public static Long id() {
        var a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !(a.getPrincipal() instanceof AppUserPrincipal p)) return null;
        return p.getId();
    }

    /** Refuses the request with 403 unless the caller holds at least one of the roles (names without "ROLE_"). */
    public static boolean hasAnyRole(String... roles) {
        var a = SecurityContextHolder.getContext().getAuthentication();
        return a != null && a.getAuthorities().stream()
                .anyMatch(g -> Arrays.stream(roles).anyMatch(r -> ("ROLE_" + r).equals(g.getAuthority())));
    }

    public static void requireAnyRole(String... roles) {
        if (!hasAnyRole(roles)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "This action needs one of these roles: " + String.join(", ", roles));
        }
    }
}
