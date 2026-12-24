package com.pharmapack.qms.training;

import com.pharmapack.qms.auth.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.*;

/** One training of one course for a group, signed once by the trainer. */
@Entity
@Table(name = "training_sessions")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TrainingSession {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private TrainingCourse course;
    @Column(name = "trained_on", nullable = false)
    private LocalDate trainedOn;
    @Column(name = "expires_on", nullable = false)
    private LocalDate expiresOn;
    @Column(nullable = false)
    private boolean passed;
    private String remarks;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trainer_id", nullable = false)
    private User trainer;
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
