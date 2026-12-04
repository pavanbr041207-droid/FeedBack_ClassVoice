package com.classvoice.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

/** Restricted: links an anonymous submission to a student. Only read by the audited investigation flow. */
@Entity
@Table(name = "identity_mapping")
public class IdentityMapping {

    @Id
    @Column(name = "submission_id")
    private Long submissionId;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    protected IdentityMapping() {
    }

    public IdentityMapping(Long submissionId, Long studentId) {
        this.submissionId = submissionId;
        this.studentId = studentId;
    }

    public Long getSubmissionId() { return submissionId; }
    public Long getStudentId() { return studentId; }
}
