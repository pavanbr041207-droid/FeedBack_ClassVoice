package com.classvoice.service;

import com.classvoice.domain.RoleName;
import com.classvoice.domain.Section;
import com.classvoice.domain.Semester;
import com.classvoice.domain.Student;
import com.classvoice.domain.User;
import com.classvoice.domain.UserStatus;
import com.classvoice.repo.StudentRepository;
import com.classvoice.repo.UserRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Whole-class and whole-department tools for the main admin: delete everyone in a class or department in one go,
 * and give everyone a new temporary password (the same one for all, or a different one for each).
 * Passwords are never stored in readable form; a "different" reset hands the list back once, to be downloaded once.
 */
@Service
public class BulkAccountService {

    public record Credential(String username, String name, String temporaryPassword) {
        public String getUsername() { return username; }
        public String getName() { return name; }
        public String getTemporaryPassword() { return temporaryPassword; }
    }

    public record ResetResult(int count, boolean shared, String sharedPassword, List<Credential> credentials) {
        public int getCount() { return count; }
        public boolean isShared() { return shared; }
        public String getSharedPassword() { return sharedPassword; }
        public List<Credential> getCredentials() { return credentials; }
    }

    public record DeleteResult(int deleted, List<String> skipped) {
        public int getDeleted() { return deleted; }
        public List<String> getSkipped() { return skipped; }
    }

    private final StudentRepository students;
    private final UserRepository users;
    private final StudentService studentService;
    private final TeacherService teacherService;
    private final UserService userService;
    private final SectionService sections;
    private final SemesterService semesters;
    private final AuditService audit;

    public BulkAccountService(StudentRepository students, UserRepository users, StudentService studentService,
                              TeacherService teacherService, UserService userService, SectionService sections,
                              SemesterService semesters, AuditService audit) {
        this.students = students;
        this.users = users;
        this.studentService = studentService;
        this.teacherService = teacherService;
        this.userService = userService;
        this.sections = sections;
        this.semesters = semesters;
        this.audit = audit;
    }

    /** Returns the password to use for everyone, or null when it is not acceptable (10 to 100 characters). */
    public static String checkShared(String raw) {
        if (raw == null || raw.isBlank() || raw.length() < 10 || raw.length() > 100) {
            return null;
        }
        return raw;
    }

    @Transactional(readOnly = true)
    public List<Section> sectionOptions() {
        return sections.list(null);
    }

    @Transactional(readOnly = true)
    public List<Semester> semesterOptions() {
        return semesters.all();
    }

    /** Everyone in the chosen section, or else everyone in the chosen semester. Nobody when neither is given. */
    @Transactional(readOnly = true)
    public List<Student> studentsIn(Long sectionId, Long semesterId) {
        if (sectionId != null) {
            return students.findAllInSection(sectionId);
        }
        if (semesterId != null) {
            return students.findAllInSemester(semesterId);
        }
        return List.of();
    }

    /** All teachers of a department, or all teachers when no department is chosen. */
    @Transactional(readOnly = true)
    public List<User> teachersIn(Long departmentId) {
        return departmentId == null
                ? users.findByRole_NameOrderByUsernameAsc(RoleName.TEACHER)
                : users.findByRole_NameAndDepartment_IdOrderByUsernameAsc(RoleName.TEACHER, departmentId);
    }

    // ---------- delete ----------

    /** Deletes every student of the class or semester, with every link to them. All or nothing. */
    @Transactional
    public int deleteStudents(Long actor, Long sectionId, Long semesterId) {
        List<Long> ids = new ArrayList<>();
        for (Student s : studentsIn(sectionId, semesterId)) {
            ids.add(s.getId());
        }
        for (Long id : ids) {
            studentService.deleteNow(actor, id);
        }
        audit.log(actor, "STUDENTS_BULK_DELETED", "STUDENT", scope(sectionId, semesterId), "count=" + ids.size());
        return ids.size();
    }

    /** Deletes the teachers of a department. A teacher with feedback sessions is skipped (suspend instead). */
    @Transactional
    public DeleteResult deleteTeachers(Long actor, Long departmentId) {
        int deleted = 0;
        List<String> skipped = new ArrayList<>();
        List<Long> ids = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (User t : teachersIn(departmentId)) {
            ids.add(t.getId());
            names.add(t.getUsername());
        }
        for (int i = 0; i < ids.size(); i++) {
            if (teacherService.hasSessions(ids.get(i))) {
                skipped.add(names.get(i));
            } else {
                teacherService.deleteNow(actor, ids.get(i));
                deleted++;
            }
        }
        audit.log(actor, "TEACHERS_BULK_DELETED", "USER", departmentId == null ? "all" : "department-" + departmentId,
                "count=" + deleted + " skipped=" + skipped.size());
        return new DeleteResult(deleted, skipped);
    }

    // ---------- passwords ----------

    /** New temporary passwords for the active students of a class or semester. sharedPassword null means different ones. */
    @Transactional
    public ResetResult resetStudents(Long actor, Long sectionId, Long semesterId, String sharedPassword) {
        List<Credential> out = new ArrayList<>();
        for (Student s : studentsIn(sectionId, semesterId)) {
            if (!s.isActive()) {
                continue;
            }
            String temp = userService.resetPassword(s.getUser().getId(), sharedPassword);
            out.add(new Credential(s.getUser().getUsername(), s.getFullName(), temp));
            audit.log(actor, "STUDENT_PASSWORD_RESET", "STUDENT", String.valueOf(s.getId()), null);
        }
        audit.log(actor, "PASSWORDS_BULK_RESET", "STUDENT", scope(sectionId, semesterId),
                "count=" + out.size() + (sharedPassword != null ? " shared" : " individual"));
        return new ResetResult(out.size(), sharedPassword != null, sharedPassword, out);
    }

    /** Same for the active teachers of a department. */
    @Transactional
    public ResetResult resetTeachers(Long actor, Long departmentId, String sharedPassword) {
        List<Credential> out = new ArrayList<>();
        for (User t : teachersIn(departmentId)) {
            if (t.getStatus() != UserStatus.ACTIVE) {
                continue;
            }
            String temp = userService.resetPassword(t.getId(), sharedPassword);
            out.add(new Credential(t.getUsername(), t.getDisplayName(), temp));
            audit.log(actor, "TEACHER_PASSWORD_RESET", "USER", String.valueOf(t.getId()), null);
        }
        audit.log(actor, "PASSWORDS_BULK_RESET", "USER", departmentId == null ? "all" : "department-" + departmentId,
                "count=" + out.size() + (sharedPassword != null ? " shared" : " individual"));
        return new ResetResult(out.size(), sharedPassword != null, sharedPassword, out);
    }

    /** The one-time sheet: username, name, temporary password. */
    public static String csv(List<Credential> list) {
        StringBuilder sb = new StringBuilder(CsvUtil.line(List.of("username", "name", "temporary_password")));
        for (Credential c : list) {
            sb.append(CsvUtil.line(List.of(c.username(), c.name(), c.temporaryPassword())));
        }
        return sb.toString();
    }

    private static String scope(Long sectionId, Long semesterId) {
        return sectionId != null ? "section-" + sectionId : "semester-" + semesterId;
    }
}
