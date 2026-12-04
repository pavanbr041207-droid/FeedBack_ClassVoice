package com.classvoice.service;

import com.classvoice.domain.FeedbackSubmission;
import com.classvoice.domain.IdentityLookup;
import com.classvoice.domain.IdentityMapping;
import com.classvoice.domain.Student;
import com.classvoice.repo.FeedbackSubmissionRepository;
import com.classvoice.repo.IdentityLookupRepository;
import com.classvoice.repo.IdentityMappingRepository;
import com.classvoice.repo.StudentRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Audited identity lookup for serious misuse only. Admin-only; every lookup stores the stated reason. */
@Service
public class InvestigationService {

    private final FeedbackSubmissionRepository submissions;
    private final IdentityMappingRepository mappings;
    private final StudentRepository students;
    private final IdentityLookupRepository lookups;
    private final AuditService audit;

    public InvestigationService(FeedbackSubmissionRepository submissions, IdentityMappingRepository mappings,
                                StudentRepository students, IdentityLookupRepository lookups, AuditService audit) {
        this.submissions = submissions;
        this.mappings = mappings;
        this.students = students;
        this.lookups = lookups;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<FeedbackSubmission> submissionsOf(Long sessionId) {
        return submissions.findBySessionIdOrderByIdAsc(sessionId);
    }

    @Transactional(readOnly = true)
    public List<IdentityLookup> recent() {
        return lookups.findTop50ByOrderByCreatedAtDesc();
    }

    @Transactional
    public Student reveal(Long adminUserId, Long submissionId, String reason) {
        String r = reason == null ? "" : reason.trim();
        if (r.length() < 20 || r.length() > 500) {
            throw new FieldValidationException("reason",
                    "State the reason for this investigation in 20 to 500 characters");
        }
        IdentityMapping mapping = mappings.findById(submissionId).orElseThrow(() -> new NotFoundException("Submission"));
        Student student = students.findById(mapping.getStudentId()).orElseThrow(() -> new NotFoundException("Student"));
        lookups.save(new IdentityLookup(adminUserId, submissionId, r));
        audit.log(adminUserId, "IDENTITY_LOOKUP", "SUBMISSION", String.valueOf(submissionId),
                "reason=" + (r.length() > 400 ? r.substring(0, 400) : r));
        return student;
    }
}
