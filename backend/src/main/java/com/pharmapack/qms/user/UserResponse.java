package com.pharmapack.qms.user;

import com.pharmapack.qms.auth.*;

import java.time.LocalDateTime;
import java.util.List;

/** Never carries the password hash. lockedUntil: null unless wrong passwords have locked the user. */
public record UserResponse(Long id, String username, String fullName, String email, String status, List<String> roles,
                           boolean mustChangePassword, LocalDateTime createdAt, LocalDateTime lockedUntil) {
    public static UserResponse from(User u, LocalDateTime lockedUntil) {
        return new UserResponse(u.getId(), u.getUsername(), u.getFullName(), u.getEmail(), u.getStatus(),
                u.getRoles().stream().map(Role::getName).sorted().toList(), u.isMustChangePassword(), u.getCreatedAt(), lockedUntil);
    }
}
