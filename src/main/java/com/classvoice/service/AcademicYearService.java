package com.classvoice.service;

import com.classvoice.domain.AcademicYear;
import com.classvoice.repo.AcademicYearRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AcademicYearService {

    private final AcademicYearRepository repository;
    private final AuditService audit;

    public AcademicYearService(AcademicYearRepository repository, AuditService audit) {
        this.repository = repository;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<AcademicYear> all() {
        return repository.findAllByOrderByStartDateDesc();
    }

    @Transactional(readOnly = true)
    public List<AcademicYear> allActive() {
        return repository.findAllByActiveTrueOrderByStartDateDesc();
    }

    @Transactional(readOnly = true)
    public AcademicYear get(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Academic year"));
    }

    @Transactional
    public AcademicYear create(Long actor, String label, LocalDate start, LocalDate end) {
        String l = label.trim();
        check(null, l, start, end);
        AcademicYear saved = repository.save(new AcademicYear(l, start, end));
        audit.log(actor, "ACADEMIC_YEAR_CREATED", "ACADEMIC_YEAR", String.valueOf(saved.getId()), "label=" + l);
        return saved;
    }

    @Transactional
    public void update(Long actor, Long id, String label, LocalDate start, LocalDate end) {
        AcademicYear y = get(id);
        String l = label.trim();
        check(id, l, start, end);
        y.update(l, start, end);
        audit.log(actor, "ACADEMIC_YEAR_UPDATED", "ACADEMIC_YEAR", String.valueOf(id), "label=" + l);
    }

    @Transactional
    public void setActive(Long actor, Long id, boolean active) {
        AcademicYear y = get(id);
        y.setActive(active);
        audit.log(actor, "ACADEMIC_YEAR_STATUS_CHANGED", "ACADEMIC_YEAR", String.valueOf(id), "active=" + active);
    }

    private void check(Long selfId, String label, LocalDate start, LocalDate end) {
        if (!end.isAfter(start)) {
            throw new FieldValidationException("endDate", "End date must be after the start date");
        }
        repository.findByLabelIgnoreCase(label)
                .filter(other -> !other.getId().equals(selfId))
                .ifPresent(other -> {
                    throw new FieldValidationException("label", "This academic year label already exists");
                });
    }
}
