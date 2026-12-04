package com.classvoice.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "identity_lookups")
public class IdentityLookup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "admin_user_id", nullable = false)
    private Long adminUserId;

    @Column(name = "submission_id", nullable = false)
    private Long submissionId;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected IdentityLookup() {
    }

    public IdentityLookup(Long adminUserId, Long submissionId, String reason) {
        this.adminUserId = adminUserId;
        this.submissionId = submissionId;
        this.reason = reason;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getAdminUserId() { return adminUserId; }
    public Long getSubmissionId() { return submissionId; }
    public String getReason() { return reason; }
    public Instant getCreatedAt() { return createdAt; }
}
