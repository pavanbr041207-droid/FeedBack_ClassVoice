package com.classvoice.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "feedback_submissions")
public class FeedbackSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false)
    private Long sessionId;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    protected FeedbackSubmission() {
    }

    public FeedbackSubmission(Long sessionId) {
        this.sessionId = sessionId;
        // coarse on purpose: only the day is kept, so the time cannot be matched to who submitted when
        this.submittedAt = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.DAYS);
    }

    public Long getId() { return id; }
    public Long getSessionId() { return sessionId; }
    public Instant getSubmittedAt() { return submittedAt; }
}
