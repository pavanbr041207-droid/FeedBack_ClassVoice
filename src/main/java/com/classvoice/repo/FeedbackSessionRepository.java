package com.classvoice.repo;

import com.classvoice.domain.FeedbackSession;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FeedbackSessionRepository extends JpaRepository<FeedbackSession, Long> {

    Optional<FeedbackSession> findByCode(String code);

    boolean existsByCode(String code);

    @Query("select f from FeedbackSession f order by f.opensAt desc")
    List<FeedbackSession> findAllNewestFirst();

    @Query("select f from FeedbackSession f where f.teacher.id = :teacherId order by f.opensAt desc")
    List<FeedbackSession> findForTeacher(@Param("teacherId") Long teacherId);

    @Query("select f from FeedbackSession f where f.section.id = :sectionId order by f.opensAt desc")
    List<FeedbackSession> findForSection(@Param("sectionId") Long sectionId);

    @Query("select f from FeedbackSession f where f.notifiedAt is null and f.cancelledAt is null and f.opensAt <= :now")
    List<FeedbackSession> findNeedingOpenNotification(@Param("now") Instant now);

    @Query("select f from FeedbackSession f where f.teacher.id = :teacherId and f.subject.id = :subjectId "
            + "and f.id <> :excludeId and f.cancelledAt is null and (f.closedAt is not null or f.closesAt <= :now) "
            + "order by f.closesAt desc")
    List<FeedbackSession> findPreviousEnded(@Param("teacherId") Long teacherId, @Param("subjectId") Long subjectId,
                                            @Param("excludeId") Long excludeId, @Param("now") Instant now);

    boolean existsByTeacher_Id(Long teacherId);

    @Query("select f from FeedbackSession f where f.reminderNotifiedAt is null and f.cancelledAt is null "
            + "and f.closedAt is null and f.opensAt <= :openedBefore and f.closesAt > :now and f.closesAt <= :soon")
    List<FeedbackSession> findNeedingReminder(@Param("now") Instant now, @Param("soon") Instant soon,
                                              @Param("openedBefore") Instant openedBefore);
}
