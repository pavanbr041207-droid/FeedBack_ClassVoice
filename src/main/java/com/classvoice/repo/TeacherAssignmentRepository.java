package com.classvoice.repo;

import com.classvoice.domain.TeacherAssignment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TeacherAssignmentRepository extends JpaRepository<TeacherAssignment, Long> {

    @Query("select a from TeacherAssignment a join fetch a.teacher t join fetch a.subject s join fetch a.section sec "
            + "join fetch sec.department d join fetch sec.semester m join fetch m.academicYear y "
            + "order by t.username asc, d.code asc, s.code asc")
    List<TeacherAssignment> findAllDetailed();

    @Query("select a from TeacherAssignment a join fetch a.subject s join fetch a.section sec "
            + "join fetch sec.department d join fetch sec.semester m join fetch m.academicYear y "
            + "where a.teacher.id = :teacherId and a.active = true order by y.startDate desc, m.semesterNumber, s.code")
    List<TeacherAssignment> findActiveForTeacher(@Param("teacherId") Long teacherId);

    Optional<TeacherAssignment> findByTeacher_IdAndSubject_IdAndSection_Id(Long teacherId, Long subjectId, Long sectionId);

    @Modifying
    @Query("delete from TeacherAssignment a where a.teacher.id = :teacherId")
    int deleteForTeacher(@Param("teacherId") Long teacherId);
}
