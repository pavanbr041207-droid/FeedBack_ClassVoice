package com.classvoice.repo;

import com.classvoice.domain.AcademicYear;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcademicYearRepository extends JpaRepository<AcademicYear, Long> {
    List<AcademicYear> findAllByOrderByStartDateDesc();

    List<AcademicYear> findAllByActiveTrueOrderByStartDateDesc();

    Optional<AcademicYear> findByLabelIgnoreCase(String label);
}
