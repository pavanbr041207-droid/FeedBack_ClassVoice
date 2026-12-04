package com.classvoice.repo;

import com.classvoice.domain.SessionQuestion;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SessionQuestionRepository extends JpaRepository<SessionQuestion, Long> {
    List<SessionQuestion> findBySessionIdOrderByDisplayOrderAscIdAsc(Long sessionId);
}
