package com.classvoice.repo;

import com.classvoice.domain.FeedbackParticipation;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;

public interface FeedbackParticipationRepository extends JpaRepository<FeedbackParticipation, Long> {
    boolean existsBySessionIdAndStudentId(Long sessionId, Long studentId);

    List<FeedbackParticipation> findByStudentIdOrderBySubmittedAtDesc(Long studentId);

    long countBySessionId(Long sessionId);

    @Modifying
    @Query("delete from FeedbackParticipation p where p.studentId = :studentId")
    int deleteByStudentId(@Param("studentId") Long studentId);
}
