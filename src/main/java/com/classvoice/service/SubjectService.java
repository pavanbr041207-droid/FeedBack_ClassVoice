package com.classvoice.service;

import com.classvoice.domain.Department;
import com.classvoice.domain.Semester;
import com.classvoice.domain.Subject;
import com.classvoice.repo.DepartmentRepository;
import com.classvoice.repo.SemesterRepository;
import com.classvoice.repo.SubjectRepository;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubjectService {

    private final SubjectRepository subjects;
    private final DepartmentRepository departments;
    private final SemesterRepository semesters;
    private final AuditService audit;

    public SubjectService(SubjectRepository subjects, DepartmentRepository departments,
                          SemesterRepository semesters, AuditService audit) {
        this.subjects = subjects;
        this.departments = departments;
        this.semesters = semesters;
        this.audit = audit;
    }

    /** departmentId null = all departments. */
    @Transactional(readOnly = true)
    public List<Subject> list(Long departmentId) {
        return departmentId == null ? subjects.findAllDetailed() : subjects.findByDepartmentDetailed(departmentId);
    }

    @Transactional(readOnly = true)
    public Subject get(Long id) {
        return subjects.findById(id).orElseThrow(() -> new NotFoundException("Subject"));
    }

    @Transactional
    public Subject create(Long actor, Long departmentId, Long semesterId, String code, String name) {
        Department dept = department(departmentId);
        Semester sem = semester(semesterId);
        if (!dept.isActive()) {
            throw new FieldValidationException("departmentId", "This department is inactive");
        }
        if (!sem.isActive()) {
            throw new FieldValidationException("semesterId", "This semester is inactive");
        }
        String c = code.trim().toUpperCase(Locale.ROOT);
        String n = name.trim();
        checkUnique(null, dept, sem, c);
        Subject saved = subjects.save(new Subject(dept, sem, c, n));
        audit.log(actor, "SUBJECT_CREATED", "SUBJECT", String.valueOf(saved.getId()),
                "dept=" + dept.getCode() + ";sem=" + sem.getSemesterNumber() + ";code=" + c);
        return saved;
    }

    @Transactional
    public void update(Long actor, Long id, Long departmentId, Long semesterId, String code, String name) {
        Subject s = get(id);
        Department dept = department(departmentId);
        Semester sem = semester(semesterId);
        if (!dept.isActive() && !dept.getId().equals(s.getDepartment().getId())) {
            throw new FieldValidationException("departmentId", "This department is inactive");
        }
        if (!sem.isActive() && !sem.getId().equals(s.getSemester().getId())) {
            throw new FieldValidationException("semesterId", "This semester is inactive");
        }
        String c = code.trim().toUpperCase(Locale.ROOT);
        String n = name.trim();
        checkUnique(id, dept, sem, c);
        s.update(dept, sem, c, n);
        audit.log(actor, "SUBJECT_UPDATED", "SUBJECT", String.valueOf(id),
                "dept=" + dept.getCode() + ";sem=" + sem.getSemesterNumber() + ";code=" + c);
    }

    @Transactional
    public void setActive(Long actor, Long id, boolean active) {
        Subject s = get(id);
        s.setActive(active);
        audit.log(actor, "SUBJECT_STATUS_CHANGED", "SUBJECT", String.valueOf(id), "active=" + active);
    }

    private Department department(Long id) {
        return departments.findById(id)
                .orElseThrow(() -> new FieldValidationException("departmentId", "Choose a department"));
    }

    private Semester semester(Long id) {
        return semesters.findById(id)
                .orElseThrow(() -> new FieldValidationException("semesterId", "Choose a semester"));
    }

    private void checkUnique(Long selfId, Department dept, Semester sem, String code) {
        subjects.findByDepartment_IdAndSemester_IdAndCodeIgnoreCase(dept.getId(), sem.getId(), code)
                .filter(other -> !other.getId().equals(selfId))
                .ifPresent(other -> {
                    throw new FieldValidationException("code",
                            "This department and semester already have a subject with that code");
                });
    }
}
