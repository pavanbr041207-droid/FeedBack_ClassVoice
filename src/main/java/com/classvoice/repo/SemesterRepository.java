package com.classvoice.repo;

import com.classvoice.domain.Semester;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SemesterRepository extends JpaRepository<Semester, Long> {

    @Query("select s from Semester s join fetch s.academicYear y order by y.startDate desc, s.semesterNumber asc")
    List<Semester> findAllWithYear();

    Optional<Semester> findByAcademicYear_IdAndSemesterNumber(Long academicYearId, int semesterNumber);

    @Query("select s from Semester s join fetch s.academicYear y where lower(y.label) = lower(:year) and s.semesterNumber = :number")
    Optional<Semester> findByYearLabelAndNumber(@Param("year") String year, @Param("number") int number);
}
