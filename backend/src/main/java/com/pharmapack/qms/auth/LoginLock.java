package com.pharmapack.qms.auth;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Wrong passwords of one user since the last right one. */
@Entity
@Table(name = "login_locks")
@Getter @Setter @NoArgsConstructor
public class LoginLock {
    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false)
    private int failed;

    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    public LoginLock(Long userId) { this.userId = userId; }
}
