package com.pharmapack.qms.user;

import com.pharmapack.qms.audit.AuditTrailService;
import com.pharmapack.qms.auth.*;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

import static com.pharmapack.qms.common.Checks.*;

/**
 * User administration. Users are disabled, never deleted: signatures and audit entries refer to them. Passwords never reach
 * the audit trail, and a password set by an administrator has to be replaced by its owner, so nobody else can sign for them.
 */
@Service
public class UserService {

    public static final String ACTIVE = "ACTIVE", INACTIVE = "INACTIVE";

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;
    private final AuditTrailService audit;
    private final LoginAttempts attempts;

    public UserService(UserRepository users, RoleRepository roles, PasswordEncoder encoder, AuditTrailService audit, LoginAttempts attempts) {
        this.users = users;
        this.roles = roles;
        this.encoder = encoder;
        this.audit = audit;
        this.attempts = attempts;
    }

    public record Create(String username, String fullName, String email, List<String> roles, String password) {}
    public record Update(String fullName, String email, List<String> roles) {}
    public record Status(String status, String reason) {}
    public record Reset(String password) {}

    @Transactional(readOnly = true)
    public List<UserResponse> list() {
        CurrentUser.requireAnyRole("ADMIN");
        var locked = attempts.locked();
        return users.findAll(Sort.by("username")).stream().map(u -> UserResponse.from(u, locked.get(u.getId()))).toList();
    }

    @Transactional
    public UserResponse create(Create x) {
        CurrentUser.requireAnyRole("ADMIN");
        String username = required(x.username(), "username").trim();
        if (!username.matches("[A-Za-z0-9._-]{3,50}")) throw new IllegalArgumentException("username must have 3 to 50 letters, digits, dots, dashes or underscores");
        if (users.existsByUsernameIgnoreCase(username)) throw conflict("User name " + username + " is already in use");
        checkPassword(x.password(), username);
        User u = User.builder().username(username).fullName(fullName(x.fullName())).email(blankToNull(x.email())).roles(find(x.roles()))
                .passwordHash(encoder.encode(x.password())).mustChangePassword(true).status(ACTIVE).createdAt(LocalDateTime.now()).build();
        User saved = users.save(u);
        audit.log("CREATE", "User", saved.getId(), "roles", null, username + ": " + names(saved));
        return response(saved);
    }

    @Transactional
    public UserResponse update(Long id, Update x) {
        CurrentUser.requireAnyRole("ADMIN");
        User u = user(id);
        String name = fullName(x.fullName()), email = blankToNull(x.email());
        Set<Role> wanted = find(x.roles());
        if (isSelf(u) && wanted.stream().noneMatch(r -> "ADMIN".equals(r.getName()))) throw conflict("You cannot remove your own ADMIN role");
        String oldRoles = names(u);
        if (!name.equals(u.getFullName())) audit.log("UPDATE", "User", id, "fullName", u.getFullName(), name);
        if (!Objects.equals(email, u.getEmail())) audit.log("UPDATE", "User", id, "email", u.getEmail(), email);
        u.setFullName(name);
        u.setEmail(email);
        u.setRoles(wanted);
        if (!oldRoles.equals(names(u))) audit.log("UPDATE", "User", id, "roles", oldRoles, names(u));
        return response(users.save(u));
    }

    @Transactional
    public UserResponse status(Long id, Status x) {
        CurrentUser.requireAnyRole("ADMIN");
        if (!ACTIVE.equals(x.status()) && !INACTIVE.equals(x.status())) throw new IllegalArgumentException("status must be ACTIVE or INACTIVE");
        required(x.reason(), "reason");
        User u = user(id);
        if (isSelf(u)) throw conflict("You cannot disable your own user");
        if (x.status().equals(u.getStatus())) throw conflict("This user is already " + x.status());
        String old = u.getStatus();
        u.setStatus(x.status());
        endSessions(u);
        audit.log("STATUS_CHANGE", "User", id, "status", old, x.status() + ": " + x.reason());
        return response(users.save(u));
    }

    /** For a forgotten password. */
    @Transactional
    public UserResponse resetPassword(Long id, Reset x) {
        CurrentUser.requireAnyRole("ADMIN");
        User u = user(id);
        if (isSelf(u)) throw conflict("Use Change password for your own password");
        checkPassword(x.password(), u.getUsername());
        u.setPasswordHash(encoder.encode(x.password()));
        u.setMustChangePassword(true);
        endSessions(u);
        attempts.clear(id);
        audit.log("PASSWORD_RESET", "User", id, null, null, null);
        return response(users.save(u));
    }

    /** Ends a lock before its time. */
    @Transactional
    public UserResponse unlock(Long id) {
        CurrentUser.requireAnyRole("ADMIN");
        User u = user(id);
        if (!attempts.clear(id)) throw conflict("This user is not locked");
        audit.log("USER_UNLOCKED", "User", id, null, null, null);
        return response(u);
    }

    /** The user's own choice; ends every session, so the caller needs a new token. */
    @Transactional
    public User changeOwnPassword(String current, String next) {
        Long id = CurrentUser.id();
        if (id == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        User u = user(id);
        attempts.requireUnlocked(id);
        if (current == null || !encoder.matches(current, u.getPasswordHash())) {
            if (attempts.failed(id, "PASSWORD_REFUSED", "Change of password")) attempts.requireUnlocked(id);
            throw new IllegalArgumentException("The current password is wrong");
        }
        checkPassword(next, u.getUsername());
        if (encoder.matches(next, u.getPasswordHash())) throw new IllegalArgumentException("Choose a password that differs from the current one");
        u.setPasswordHash(encoder.encode(next));
        u.setMustChangePassword(false);
        endSessions(u);
        audit.log("PASSWORD_CHANGE", "User", id, null, null, null);
        return users.save(u);
    }

    // ------------------------------------------------------------------ rules

    static void checkPassword(String password, String username) {
        if (password == null || password.length() < 8) throw new IllegalArgumentException("The password needs at least 8 characters");
        // BCrypt reads no further than 72 bytes
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) throw new IllegalArgumentException("The password is too long");
        if (password.chars().noneMatch(Character::isLetter) || password.chars().noneMatch(Character::isDigit)) {
            throw new IllegalArgumentException("The password needs a letter and a digit");
        }
        if (password.toLowerCase(Locale.ROOT).contains(username.toLowerCase(Locale.ROOT))) throw new IllegalArgumentException("The password must not contain the user name");
    }

    private Set<Role> find(List<String> names) {
        if (names == null || names.isEmpty()) throw new IllegalArgumentException("Choose at least one role");
        Set<String> wanted = new HashSet<>(names);
        Set<Role> found = new HashSet<>(roles.findByNameIn(wanted));
        if (found.size() != wanted.size()) throw new IllegalArgumentException("Unknown role in " + names);
        return found;
    }

    private static String fullName(String name) {
        String n = required(name, "fullName").trim();
        if (n.length() > 150) throw new IllegalArgumentException("fullName is too long");
        return n;
    }

    private UserResponse response(User u) { return UserResponse.from(u, attempts.locked().get(u.getId())); }
    private User user(Long id) { return users.findById(id).orElseThrow(() -> new IllegalArgumentException("User not found")); }
    private static void endSessions(User u) { u.setTokenVersion(u.getTokenVersion() + 1); }
    private static boolean isSelf(User u) { return u.getId().equals(CurrentUser.id()); }
    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
    private static String names(User u) { return String.join(", ", u.getRoles().stream().map(Role::getName).sorted().toList()); }
}
