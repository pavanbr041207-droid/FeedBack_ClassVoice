package com.classvoice.repo;

import com.classvoice.domain.IdentityMapping;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;

public interface IdentityMappingRepository extends JpaRepository<IdentityMapping, Long> {

    @Modifying
    @Query("delete from IdentityMapping m where m.studentId = :studentId")
    int deleteByStudentId(@Param("studentId") Long studentId);
}
