package com.pharmapack.qms.demo;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import com.pharmapack.qms.esignature.SignatureService;
import com.pharmapack.qms.user.UserService;
import jakarta.servlet.http.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.*;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Supplier;

import static com.pharmapack.qms.common.Checks.conflict;

/**
 * The people of the demo batch. They exist only for this: nobody can log in as one of them, and no signature of the demo ever
 * carries the name of a real user. Each demo gives them a new random password that is never shown, and they sign with it
 * like everyone else, so the signature rules have no back door.
 */
@Component
public class DemoActors {

    static final String MAIL_DOMAIN = "@demo.invalid";

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;
    private final AuditTrailService audit;
    private final SecureRandom random = new SecureRandom();

    public DemoActors(UserRepository users, RoleRepository roles, PasswordEncoder encoder, AuditTrailService audit) {
        this.users = users;
        this.roles = roles;
        this.encoder = encoder;
        this.audit = audit;
    }

    public record Actor(User user, String password) {}

    Actor prepare(String username, String fullName, String role) {
        User u = users.findByUsername(username).orElse(null);
        if (u != null && !(username + MAIL_DOMAIN).equals(u.getEmail())) throw conflict("User name " + username + " belongs to a real user; the demo cannot use it");
        boolean isNew = u == null;
        if (isNew) u = User.builder().username(username).email(username + MAIL_DOMAIN).createdAt(LocalDateTime.now()).build();
        byte[] secret = new byte[24];
        random.nextBytes(secret);
        String password = Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
        u.setFullName(fullName);
        u.setRoles(new HashSet<>(roles.findByNameIn(List.of(role))));
        u.setPasswordHash(encoder.encode(password));
        u.setStatus(UserService.INACTIVE);
        User saved = users.save(u);
        if (isNew) audit.log("CREATE", "User", saved.getId(), "roles", null, username + ": " + role + ", for demo batches only, cannot log in");
        return new Actor(saved, password);
    }

    /** Does the work in the name of the actor, and gives the request back to its own user whatever happens. */
    <T> T as(Actor actor, Supplier<T> work) {
        SecurityContext caller = SecurityContextHolder.getContext();
        RequestAttributes own = RequestContextHolder.currentRequestAttributes();
        try {
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            AppUserPrincipal principal = new AppUserPrincipal(actor.user());
            context.setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
            SecurityContextHolder.setContext(context);
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new HttpServletRequestWrapper(((ServletRequestAttributes) own).getRequest()) {
                @Override
                public String getHeader(String name) {
                    return SignatureService.PASSWORD_HEADER.equalsIgnoreCase(name) ? actor.password() : super.getHeader(name);
                }
            }));
            return work.get();
        } finally {
            RequestContextHolder.setRequestAttributes(own);
            SecurityContextHolder.setContext(caller);
        }
    }
}
