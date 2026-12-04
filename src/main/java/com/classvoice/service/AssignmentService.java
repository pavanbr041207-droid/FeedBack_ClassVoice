package com.classvoice.service;

import com.classvoice.domain.RoleName;
import com.classvoice.domain.Section;
import com.classvoice.domain.Subject;
import com.classvoice.domain.TeacherAssignment;
import com.classvoice.domain.User;
import com.classvoice.domain.UserStatus;
import com.classvoice.repo.SectionRepository;
import com.classvoice.repo.SubjectRepository;
import com.classvoice.repo.TeacherAssignmentRepository;
import com.classvoice.repo.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AssignmentService {

    private final TeacherAssignmentRepository assignments;
    private final UserRepository users;
    private final SubjectRepository subjects;
    private final SectionRepository sections;
    private final AuditService audit;

    public AssignmentService(TeacherAssignmentRepository assignments, UserRepository users,
                             SubjectRepository subjects, SectionRepository sections, AuditService audit) {
        this.assignments = assignments;
        this.users = users;
        this.subjects = subjects;
        this.sections = sections;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<TeacherAssignment> all() {
        return assignments.findAllDetailed();
    }

    @Transactional(readOnly = true)
    public List<TeacherAssignment> forTeacher(Long teacherId) {
        return assignments.findActiveForTeacher(teacherId);
    }

    @Transactional
    public TeacherAssignment create(Long actor, Long teacherId, Long subjectId, Long sectionId) {
        User teacher = teacherId == null ? null : users.findById(teacherId).orElse(null);
        if (teacher == null || !RoleName.TEACHER.equals(teacher.getRole().getName())
                || teacher.getStatus() != UserStatus.ACTIVE) {
            throw new FieldValidationException("teacherId", "Choose an approved, active teacher");
        }
        Subject subject = subjectId == null ? null : subjects.findById(subjectId).orElse(null);
        if (subject == null || !subject.isActive()) {
            throw new FieldValidationException("subjectId", "Choose an active subject");
        }
        Section section = sectionId == null ? null : sections.findById(sectionId).orElse(null);
        if (section == null || !section.isActive()) {
            throw new FieldValidationException("sectionId", "Choose an active section");
        }
        if (!subject.getDepartment().getId().equals(section.getDepartment().getId())
                || !subject.getSemester().getId().equals(section.getSemester().getId())) {
            throw new FieldValidationException("sectionId",
                    "The subject and the section must belong to the same department and semester");
        }
        assignments.findByTeacher_IdAndSubject_IdAndSection_Id(teacherId, subjectId, sectionId).ifPresent(a -> {
            throw new FieldValidationException("subjectId", "This teacher already has that assignment");
        });
        TeacherAssignment saved = assignments.save(new TeacherAssignment(teacher, subject, section));
        audit.log(actor, "ASSIGNMENT_CREATED", "ASSIGNMENT", String.valueOf(saved.getId()),
                "teacher=" + teacher.getUsername() + ";subject=" + subject.getCode());
        return saved;
    }

    @Transactional
    public void setActive(Long actor, Long id, boolean active) {
        TeacherAssignment a = assignments.findById(id).orElseThrow(() -> new NotFoundException("Assignment"));
        a.setActive(active);
        audit.log(actor, "ASSIGNMENT_STATUS_CHANGED", "ASSIGNMENT", String.valueOf(id), "active=" + active);
    }
}
