package com.classvoice.service;

import com.classvoice.domain.Department;
import com.classvoice.repo.DepartmentRepository;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DepartmentService {

    private final DepartmentRepository repository;
    private final AuditService audit;

    public DepartmentService(DepartmentRepository repository, AuditService audit) {
        this.repository = repository;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<Department> all() {
        return repository.findAllByOrderByCodeAsc();
    }

    @Transactional(readOnly = true)
    public List<Department> allActive() {
        return repository.findAllByOrderByCodeAsc().stream().filter(Department::isActive).toList();
    }

    @Transactional(readOnly = true)
    public Department get(Long id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Department"));
    }

    /** Common engineering branches offered as a one-click starting point. All of them stay editable. */
    public static final List<String[]> COMMON_BRANCHES = List.of(
            new String[] {"CSE", "Computer Science and Engineering"},
            new String[] {"ISE", "Information Science and Engineering"},
            new String[] {"AIML", "Artificial Intelligence and Machine Learning"},
            new String[] {"AIDS", "Artificial Intelligence and Data Science"},
            new String[] {"ECE", "Electronics and Communication Engineering"},
            new String[] {"EEE", "Electrical and Electronics Engineering"},
            new String[] {"ME", "Mechanical Engineering"},
            new String[] {"CE", "Civil Engineering"},
            new String[] {"BT", "Biotechnology"},
            new String[] {"CHE", "Chemical Engineering"});

    /** Adds the common branches that do not exist yet (matched by code or name, ignoring case). Returns how many were added. */
    @Transactional
    public int addCommonBranches(Long actor) {
        int added = 0;
        for (String[] b : COMMON_BRANCHES) {
            boolean exists = repository.findByCodeIgnoreCase(b[0]).isPresent()
                    || repository.findByNameIgnoreCase(b[1]).isPresent();
            if (!exists) {
                Department saved = repository.save(new Department(b[0], b[1]));
                audit.log(actor, "DEPARTMENT_CREATED", "DEPARTMENT", String.valueOf(saved.getId()),
                        "code=" + b[0] + ";preset=true");
                added++;
            }
        }
        audit.log(actor, "DEPARTMENT_PRESET_ADDED", "DEPARTMENT", null, "added=" + added);
        return added;
    }

    @Transactional
    public Department create(Long actor, String code, String name) {
        String c = code.trim().toUpperCase(Locale.ROOT);
        String n = name.trim();
        checkUnique(null, c, n);
        Department saved = repository.save(new Department(c, n));
        audit.log(actor, "DEPARTMENT_CREATED", "DEPARTMENT", String.valueOf(saved.getId()), "code=" + c);
        return saved;
    }

    @Transactional
    public void update(Long actor, Long id, String code, String name) {
        Department d = get(id);
        String c = code.trim().toUpperCase(Locale.ROOT);
        String n = name.trim();
        checkUnique(id, c, n);
        d.update(c, n);
        audit.log(actor, "DEPARTMENT_UPDATED", "DEPARTMENT", String.valueOf(id), "code=" + c);
    }

    @Transactional
    public void setActive(Long actor, Long id, boolean active) {
        Department d = get(id);
        d.setActive(active);
        audit.log(actor, "DEPARTMENT_STATUS_CHANGED", "DEPARTMENT", String.valueOf(id), "active=" + active);
    }

    private void checkUnique(Long selfId, String code, String name) {
        repository.findByCodeIgnoreCase(code)
                .filter(other -> !other.getId().equals(selfId))
                .ifPresent(other -> {
                    throw new FieldValidationException("code", "This code is already used by another department");
                });
        repository.findByNameIgnoreCase(name)
                .filter(other -> !other.getId().equals(selfId))
                .ifPresent(other -> {
                    throw new FieldValidationException("name", "This name is already used by another department");
                });
    }
}
