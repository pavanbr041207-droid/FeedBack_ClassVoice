package com.classvoice.service;

import com.classvoice.domain.Department;
import com.classvoice.domain.Section;
import com.classvoice.domain.Semester;
import com.classvoice.repo.DepartmentRepository;
import com.classvoice.repo.SectionRepository;
import com.classvoice.repo.SemesterRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SectionService {

    private final SectionRepository sections;
    private final DepartmentRepository departments;
    private final SemesterRepository semesters;
    private final AuditService audit;

    public SectionService(SectionRepository sections, DepartmentRepository departments,
                          SemesterRepository semesters, AuditService audit) {
        this.sections = sections;
        this.departments = departments;
        this.semesters = semesters;
        this.audit = audit;
    }

    /** departmentId null = all departments. */
    @Transactional(readOnly = true)
    public List<Section> list(Long departmentId) {
        return departmentId == null ? sections.findAllDetailed() : sections.findByDepartmentDetailed(departmentId);
    }

    @Transactional(readOnly = true)
    public Section get(Long id) {
        return sections.findById(id).orElseThrow(() -> new NotFoundException("Section"));
    }

    @Transactional
    public Section create(Long actor, Long departmentId, Long semesterId, String name) {
        Department dept = department(departmentId);
        Semester sem = semester(semesterId);
        if (!dept.isActive()) {
            throw new FieldValidationException("departmentId", "This department is inactive");
        }
        if (!sem.isActive()) {
            throw new FieldValidationException("semesterId", "This semester is inactive");
        }
        String n = name.trim();
        checkUnique(null, dept, sem, n);
        Section saved = sections.save(new Section(dept, sem, n));
        audit.log(actor, "SECTION_CREATED", "SECTION", String.valueOf(saved.getId()),
                "dept=" + dept.getCode() + ";sem=" + sem.getSemesterNumber() + ";name=" + n);
        return saved;
    }

    @Transactional
    public void update(Long actor, Long id, Long departmentId, Long semesterId, String name) {
        Section s = get(id);
        Department dept = department(departmentId);
        Semester sem = semester(semesterId);
        if (!dept.isActive() && !dept.getId().equals(s.getDepartment().getId())) {
            throw new FieldValidationException("departmentId", "This department is inactive");
        }
        if (!sem.isActive() && !sem.getId().equals(s.getSemester().getId())) {
            throw new FieldValidationException("semesterId", "This semester is inactive");
        }
        String n = name.trim();
        checkUnique(id, dept, sem, n);
        s.update(dept, sem, n);
        audit.log(actor, "SECTION_UPDATED", "SECTION", String.valueOf(id),
                "dept=" + dept.getCode() + ";sem=" + sem.getSemesterNumber() + ";name=" + n);
    }

    @Transactional
    public void setActive(Long actor, Long id, boolean active) {
        Section s = get(id);
        s.setActive(active);
        audit.log(actor, "SECTION_STATUS_CHANGED", "SECTION", String.valueOf(id), "active=" + active);
    }

    private Department department(Long id) {
        return departments.findById(id)
                .orElseThrow(() -> new FieldValidationException("departmentId", "Choose a department"));
    }

    private Semester semester(Long id) {
        return semesters.findById(id)
                .orElseThrow(() -> new FieldValidationException("semesterId", "Choose a semester"));
    }

    private void checkUnique(Long selfId, Department dept, Semester sem, String name) {
        sections.findByDepartment_IdAndSemester_IdAndNameIgnoreCase(dept.getId(), sem.getId(), name)
                .filter(other -> !other.getId().equals(selfId))
                .ifPresent(other -> {
                    throw new FieldValidationException("name",
                            "This department and semester already have a section with that name");
                });
    }
}
