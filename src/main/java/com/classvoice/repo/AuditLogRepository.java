package com.classvoice.repo;

import com.classvoice.domain.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    long countByAction(String action);

    java.util.List<com.classvoice.domain.AuditLog> findTop200ByOrderByIdDesc();

    java.util.List<com.classvoice.domain.AuditLog> findTop200ByActionStartingWithOrderByIdDesc(String prefix);

    @Modifying
    @Query("update AuditLog a set a.actorUserId = null where a.actorUserId = :userId")
    int clearActor(@Param("userId") Long userId);
}
