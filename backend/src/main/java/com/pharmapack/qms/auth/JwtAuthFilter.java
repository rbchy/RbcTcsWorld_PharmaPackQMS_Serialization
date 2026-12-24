package com.pharmapack.qms.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Reads the "Authorization: Bearer &lt;jwt&gt;" header (if present), validates the
 * token, and — when valid — populates the SecurityContext so downstream
 * @PreAuthorize / SecurityConfig role checks see an authenticated user.
 * Requests with no/invalid token simply fall through unauthenticated; SecurityConfig
 * decides whether the target endpoint requires auth.
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;

    public JwtAuthFilter(JwtService jwtService, CustomUserDetailsService userDetailsService) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
    }

    private static boolean mustChangePasswordFirst(HttpServletRequest request) {
        var a = SecurityContextHolder.getContext().getAuthentication();
        return a != null && a.getPrincipal() instanceof AppUserPrincipal p && p.getUser().isMustChangePassword()
                && request.getRequestURI().startsWith("/api/") && !request.getRequestURI().startsWith("/api/auth/");
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                     @NonNull HttpServletResponse response,
                                     @NonNull FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            try {
                String username = jwtService.extractUsername(token);
                if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                    AppUserPrincipal userDetails = (AppUserPrincipal) userDetailsService.loadUserByUsername(username);
                    // A disabled user, or a session from before a password change, is out at once, not when the token expires.
                    if (jwtService.isValid(token, username) && userDetails.isEnabled()
                            && jwtService.tokenVersion(token) == userDetails.getUser().getTokenVersion()) {
                        var authToken = new UsernamePasswordAuthenticationToken(
                                userDetails, null, userDetails.getAuthorities());
                        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authToken);
                    }
                }
            } catch (Exception ignored) {
                // Malformed/expired token: leave the request unauthenticated; SecurityConfig will 401/403 it.
            }
        }
        if (mustChangePasswordFirst(request)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.getWriter().write("{\"status\":403,\"error\":\"PASSWORD_CHANGE_REQUIRED\",\"message\":\"Change your password first\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
