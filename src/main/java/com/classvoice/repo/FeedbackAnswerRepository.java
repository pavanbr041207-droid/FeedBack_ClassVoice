package com.classvoice.repo;

import com.classvoice.domain.FeedbackAnswer;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FeedbackAnswerRepository extends JpaRepository<FeedbackAnswer, Long> {

    @Query("select a from FeedbackAnswer a where a.submissionId in "
            + "(select s.id from FeedbackSubmission s where s.sessionId = :sessionId)")
    List<FeedbackAnswer> findBySession(@Param("sessionId") Long sessionId);
}
