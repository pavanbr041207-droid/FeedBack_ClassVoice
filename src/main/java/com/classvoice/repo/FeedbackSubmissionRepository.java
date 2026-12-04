package com.classvoice.repo;

import com.classvoice.domain.FeedbackSubmission;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeedbackSubmissionRepository extends JpaRepository<FeedbackSubmission, Long> {
    long countBySessionId(Long sessionId);

    List<FeedbackSubmission> findBySessionIdOrderByIdAsc(Long sessionId);
}
