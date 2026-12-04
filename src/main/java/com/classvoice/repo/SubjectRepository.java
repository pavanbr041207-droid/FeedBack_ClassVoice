package com.classvoice.repo;

import com.classvoice.domain.Subject;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubjectRepository extends JpaRepository<Subject, Long> {

    @Query("select s from Subject s join fetch s.department d join fetch s.semester m join fetch m.academicYear y "
            + "order by d.code asc, y.startDate desc, m.semesterNumber asc, s.code asc")
    List<Subject> findAllDetailed();

    @Query("select s from Subject s join fetch s.department d join fetch s.semester m join fetch m.academicYear y "
            + "where d.id = :departmentId "
            + "order by y.startDate desc, m.semesterNumber asc, s.code asc")
    List<Subject> findByDepartmentDetailed(@Param("departmentId") Long departmentId);

    Optional<Subject> findByDepartment_IdAndSemester_IdAndCodeIgnoreCase(Long departmentId, Long semesterId, String code);
}
