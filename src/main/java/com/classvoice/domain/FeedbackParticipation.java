package com.classvoice.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "feedback_participation")
public class FeedbackParticipation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false)
    private Long sessionId;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    protected FeedbackParticipation() {
    }

    public FeedbackParticipation(Long sessionId, Long studentId) {
        this.sessionId = sessionId;
        this.studentId = studentId;
        this.submittedAt = Instant.now();
    }

    public Long getSessionId() { return sessionId; }
    public Long getStudentId() { return studentId; }
    public Instant getSubmittedAt() { return submittedAt; }
}
