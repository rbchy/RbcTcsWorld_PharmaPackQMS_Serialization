package com.pharmapack.qms.auth;

import com.pharmapack.qms.user.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UserService userService;
    private final UserRepository users;
    private final LoginAttempts attempts;
    private final JwtService jwtService;

    public AuthController(AuthenticationManager authenticationManager, UserService userService, UserRepository users, LoginAttempts attempts,
                          JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.userService = userService;
        this.users = users;
        this.attempts = attempts;
        this.jwtService = jwtService;
    }

    public record LoginRequest(String username, String password) {}

    public record LoginResponse(String token, Long userId, String username, String fullName, java.util.List<String> roles,
                                boolean mustChangePassword) {}

    public record ChangePassword(String currentPassword, String newPassword) {}

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest req) {
        if (req.username() == null || req.username().isBlank() || req.password() == null || req.password().isBlank()) {
            throw new IllegalArgumentException("Username and password are required");
        }
        Long known = users.findByUsername(req.username()).map(User::getId).orElse(null);
        if (known != null) attempts.requireUnlocked(known);
        Authentication auth;
        try {
            auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(req.username(), req.password()));
        } catch (BadCredentialsException | DisabledException e) {
            if (known != null && attempts.failed(known, "LOGIN_FAILED", null)) attempts.requireUnlocked(known);
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        AppUserPrincipal principal = (AppUserPrincipal) auth.getPrincipal();
        attempts.clear(principal.getId());
        return withNewToken(principal);
    }

    /** Ends all other sessions of the user; this one goes on with the token in the answer. */
    @PostMapping("/change-password")
    public LoginResponse changePassword(@RequestBody ChangePassword x) {
        return withNewToken(new AppUserPrincipal(userService.changeOwnPassword(x.currentPassword(), x.newPassword())));
    }

    private LoginResponse withNewToken(AppUserPrincipal p) {
        return response(p, jwtService.generateToken(p.getUsername(), p.getRoleNames(), p.getId(), p.getUser().getTokenVersion()));
    }

    private static LoginResponse response(AppUserPrincipal p, String token) {
        return new LoginResponse(token, p.getId(), p.getUsername(), p.getFullName(), p.getRoleNames(), p.getUser().isMustChangePassword());
    }

    /** Lets the frontend re-validate a stored token on app load / page refresh without re-prompting for a password. */
    @GetMapping("/me")
    public LoginResponse me() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AppUserPrincipal principal)) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        }
        return response(principal, null);
    }
}
