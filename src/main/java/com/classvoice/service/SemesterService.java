package com.classvoice.service;

import com.classvoice.domain.AcademicYear;
import com.classvoice.domain.Semester;
import com.classvoice.repo.AcademicYearRepository;
import com.classvoice.repo.SemesterRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SemesterService {

    private final SemesterRepository semesters;
    private final AcademicYearRepository years;
    private final AuditService audit;

    public SemesterService(SemesterRepository semesters, AcademicYearRepository years, AuditService audit) {
        this.semesters = semesters;
        this.years = years;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<Semester> all() {
        return semesters.findAllWithYear();
    }

    @Transactional(readOnly = true)
    public List<Semester> allActive() {
        return semesters.findAllWithYear().stream().filter(Semester::isActive).toList();
    }

    @Transactional(readOnly = true)
    public Semester get(Long id) {
        return semesters.findById(id).orElseThrow(() -> new NotFoundException("Semester"));
    }

    @Transactional
    public Semester create(Long actor, Long yearId, int number, String displayName,
                           LocalDate start, LocalDate end, LocalDate promotion) {
        AcademicYear year = years.findById(yearId)
                .orElseThrow(() -> new FieldValidationException("academicYearId", "Choose an academic year"));
        if (!year.isActive()) {
            throw new FieldValidationException("academicYearId", "This academic year is inactive");
        }
        String name = displayName.trim();
        check(null, year, number, start, end, promotion);
        Semester saved = semesters.save(new Semester(year, number, name, start, end, promotion));
        audit.log(actor, "SEMESTER_CREATED", "SEMESTER", String.valueOf(saved.getId()),
                "year=" + year.getLabel() + ";no=" + number);
        return saved;
    }

    @Transactional
    public void update(Long actor, Long id, Long yearId, int number, String displayName,
                       LocalDate start, LocalDate end, LocalDate promotion) {
        Semester s = get(id);
        AcademicYear year = years.findById(yearId)
                .orElseThrow(() -> new FieldValidationException("academicYearId", "Choose an academic year"));
        if (!year.isActive() && !year.getId().equals(s.getAcademicYear().getId())) {
            throw new FieldValidationException("academicYearId", "This academic year is inactive");
        }
        String name = displayName.trim();
        check(id, year, number, start, end, promotion);
        s.update(year, number, name, start, end, promotion);
        audit.log(actor, "SEMESTER_UPDATED", "SEMESTER", String.valueOf(id),
                "year=" + year.getLabel() + ";no=" + number);
    }

    @Transactional
    public void setActive(Long actor, Long id, boolean active) {
        Semester s = get(id);
        s.setActive(active);
        audit.log(actor, "SEMESTER_STATUS_CHANGED", "SEMESTER", String.valueOf(id), "active=" + active);
    }

    private void check(Long selfId, AcademicYear year, int number,
                       LocalDate start, LocalDate end, LocalDate promotion) {
        if (number < 1 || number > 12) {
            throw new FieldValidationException("semesterNumber", "Semester number must be 1 to 12");
        }
        if (!end.isAfter(start)) {
            throw new FieldValidationException("endDate", "End date must be after the start date");
        }
        if (start.isBefore(year.getStartDate())) {
            throw new FieldValidationException("startDate", "Start date is before the academic year starts");
        }
        if (end.isAfter(year.getEndDate())) {
            throw new FieldValidationException("endDate", "End date is after the academic year ends");
        }
        if (promotion.isBefore(end)) {
            throw new FieldValidationException("promotionDate", "Promotion date must be on or after the end date");
        }
        semesters.findByAcademicYear_IdAndSemesterNumber(year.getId(), number)
                .filter(other -> !other.getId().equals(selfId))
                .ifPresent(other -> {
                    throw new FieldValidationException("semesterNumber",
                            "This academic year already has that semester number");
                });
    }
}
