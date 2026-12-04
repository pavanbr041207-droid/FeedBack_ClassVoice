package com.classvoice.service;

import com.classvoice.domain.Department;
import com.classvoice.domain.Section;
import com.classvoice.domain.Semester;
import com.classvoice.domain.Student;
import com.classvoice.domain.UserStatus;
import com.classvoice.repo.DepartmentRepository;
import com.classvoice.repo.SectionRepository;
import com.classvoice.repo.SemesterRepository;
import com.classvoice.repo.StudentRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Semester promotion for one department: each active student moves to the section with the same name in the next
 * semester. Students with no matching section are listed and left where they are. Nothing happens before the
 * semester's promotion date unless the admin explicitly runs it early (which is logged).
 */
@Service
public class PromotionService {

    public record Move(Student student, Section target) {
        public Student getStudent() {
            return student;
        }

        public Section getTarget() {
            return target;
        }
    }

    public record Skip(Student student, String reason) {
        public Student getStudent() {
            return student;
        }

        public String getReason() {
            return reason;
        }
    }

    public record Preview(Department department, Semester from, Semester to, List<Move> moves, List<Skip> skips,
                          boolean dateReached) {
        public Department getDepartment() {
            return department;
        }

        public Semester getFrom() {
            return from;
        }

        public Semester getTo() {
            return to;
        }

        public List<Move> getMoves() {
            return moves;
        }

        public List<Skip> getSkips() {
            return skips;
        }

        public boolean isDateReached() {
            return dateReached;
        }
    }

    public record GraduationPreview(Department department, Semester from, List<Student> students, boolean dateReached) {
        public Department getDepartment() {
            return department;
        }

        public Semester getFrom() {
            return from;
        }

        public List<Student> getStudents() {
            return students;
        }

        public boolean isDateReached() {
            return dateReached;
        }
    }

    private final StudentRepository students;
    private final DepartmentRepository departments;
    private final SemesterRepository semesters;
    private final SectionRepository sections;
    private final UserService userService;
    private final AuditService audit;
    private final AppTime time;

    public PromotionService(StudentRepository students, DepartmentRepository departments, SemesterRepository semesters,
                            SectionRepository sections, UserService userService, AuditService audit, AppTime time) {
        this.students = students;
        this.departments = departments;
        this.semesters = semesters;
        this.sections = sections;
        this.userService = userService;
        this.audit = audit;
        this.time = time;
    }

    @Transactional(readOnly = true)
    public Preview preview(Long departmentId, Long fromId, Long toId) {
        Department dept = department(departmentId);
        Semester from = semester(fromId, "fromId");
        Semester to = semester(toId, "toId");
        if (from.getId().equals(to.getId())) {
            throw new FieldValidationException("toId", "Choose a different semester to promote into");
        }
        if (!to.isActive()) {
            throw new FieldValidationException("toId", "The target semester is inactive");
        }
        List<Move> moves = new ArrayList<>();
        List<Skip> skips = new ArrayList<>();
        for (Student s : students.findActiveInSemesterAndDepartment(from.getId(), dept.getId())) {
            Section target = sections.findByDepartment_IdAndSemester_IdAndNameIgnoreCase(
                    dept.getId(), to.getId(), s.getSection().getName()).orElse(null);
            if (target == null) {
                skips.add(new Skip(s, "No section named " + s.getSection().getName() + " in " + to.getDisplayName()));
            } else if (!target.isActive()) {
                skips.add(new Skip(s, "Section " + target.getName() + " in " + to.getDisplayName() + " is inactive"));
            } else {
                moves.add(new Move(s, target));
            }
        }
        return new Preview(dept, from, to, moves, skips, dateReached(from));
    }

    @Transactional(readOnly = true)
    public GraduationPreview previewGraduation(Long departmentId, Long fromId) {
        Department dept = department(departmentId);
        Semester from = semester(fromId, "fromId");
        return new GraduationPreview(dept, from, students.findActiveInSemesterAndDepartment(from.getId(), dept.getId()),
                dateReached(from));
    }

    /** Returns how many students were moved. */
    @Transactional
    public int promote(Long actor, Long departmentId, Long fromId, Long toId, boolean runEarly) {
        Preview p = preview(departmentId, fromId, toId);
        requireDate(p.from(), p.dateReached(), runEarly);
        for (Move m : p.moves()) {
            Student s = m.student();
            s.update(s.getFullName(), m.target(), s.getAdmissionYear(), s.getExpectedGraduationDate(),
                    s.getMobile(), s.getEmail());
        }
        audit.log(actor, "PROMOTION_BATCH", "DEPARTMENT", String.valueOf(p.department().getId()),
                "from=" + p.from().getDisplayName() + ";to=" + p.to().getDisplayName() + ";moved=" + p.moves().size()
                        + ";skipped=" + p.skips().size() + (runEarly && !p.dateReached() ? ";early=true" : ""));
        return p.moves().size();
    }

    /** For the final semester: deactivates the accounts of the department's active students in that semester. */
    @Transactional
    public int graduate(Long actor, Long departmentId, Long fromId, boolean runEarly) {
        Department dept = department(departmentId);
        Semester from = semester(fromId, "fromId");
        requireDate(from, dateReached(from), runEarly);
        List<Student> list = students.findActiveInSemesterAndDepartment(from.getId(), dept.getId());
        for (Student s : list) {
            userService.setStatus(s.getUser().getId(), UserStatus.DISABLED);
        }
        audit.log(actor, "GRADUATION_BATCH", "DEPARTMENT", String.valueOf(dept.getId()),
                "semester=" + from.getDisplayName() + ";graduated=" + list.size());
        return list.size();
    }

    private boolean dateReached(Semester from) {
        return !LocalDate.now(time.zone()).isBefore(from.getPromotionDate());
    }

    private void requireDate(Semester from, boolean reached, boolean runEarly) {
        if (!reached && !runEarly) {
            throw new FieldValidationException("runEarly", "The promotion date of " + from.getDisplayName() + " is "
                    + from.getPromotionDate() + ". Tick \"run early\" to promote before that date.");
        }
    }

    private Department department(Long id) {
        return id == null ? fail("departmentId", "Choose a department")
                : departments.findById(id).orElseGet(() -> fail("departmentId", "Choose a department"));
    }

    private Semester semester(Long id, String field) {
        return id == null ? fail(field, "Choose a semester")
                : semesters.findById(id).orElseGet(() -> fail(field, "Choose a semester"));
    }

    private static <T> T fail(String field, String message) {
        throw new FieldValidationException(field, message);
    }
}
