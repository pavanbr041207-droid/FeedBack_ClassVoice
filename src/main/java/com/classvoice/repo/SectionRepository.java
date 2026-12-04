package com.classvoice.repo;

import com.classvoice.domain.Section;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SectionRepository extends JpaRepository<Section, Long> {

    @Query("select s from Section s join fetch s.department d join fetch s.semester m join fetch m.academicYear y "
            + "order by d.code asc, y.startDate desc, m.semesterNumber asc, s.name asc")
    List<Section> findAllDetailed();

    @Query("select s from Section s join fetch s.department d join fetch s.semester m join fetch m.academicYear y "
            + "where d.id = :departmentId "
            + "order by y.startDate desc, m.semesterNumber asc, s.name asc")
    List<Section> findByDepartmentDetailed(@Param("departmentId") Long departmentId);

    Optional<Section> findByDepartment_IdAndSemester_IdAndNameIgnoreCase(Long departmentId, Long semesterId, String name);

    @Query("select s from Section s join fetch s.department d join fetch s.semester m join fetch m.academicYear y "
            + "where lower(d.code) = lower(:dept) and lower(y.label) = lower(:year) "
            + "and m.semesterNumber = :sem and lower(s.name) = lower(:name)")
    Optional<Section> findByReference(@Param("dept") String dept, @Param("year") String year,
                                      @Param("sem") int sem, @Param("name") String name);
}
