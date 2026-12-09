package com.classvoice.service;

import com.classvoice.domain.RoleName;
import com.classvoice.domain.Section;
import com.classvoice.domain.Student;
import com.classvoice.domain.User;
import com.classvoice.domain.UserStatus;
import com.classvoice.repo.AuditLogRepository;
import com.classvoice.repo.FeedbackParticipationRepository;
import com.classvoice.repo.IdentityMappingRepository;
import com.classvoice.repo.NotificationRepository;
import com.classvoice.repo.SectionRepository;
import com.classvoice.repo.StudentRepository;
import com.classvoice.repo.UserRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentService {

    public record Created(Student student, String temporaryPassword) {

        public Student getStudent() {
            return student;
        }

        public String getTemporaryPassword() {
            return temporaryPassword;
        }
    }

    private static final Pattern USN = Pattern.compile("[A-Za-z0-9._-]{3,32}");
    private static final Pattern MOBILE = Pattern.compile("[0-9+ -]{7,20}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private final StudentRepository students;
    private final SectionRepository sections;
    private final UserService userService;
    private final AuditService audit;
    private final UserRepository users;
    private final IdentityMappingRepository mappings;
    private final FeedbackParticipationRepository participation;
    private final NotificationRepository notifications;
    private final AuditLogRepository auditLogs;

    public StudentService(StudentRepository students, SectionRepository sections,
                          UserService userService, AuditService audit, UserRepository users,
                          IdentityMappingRepository mappings, FeedbackParticipationRepository participation,
                          NotificationRepository notifications, AuditLogRepository auditLogs) {
        this.students = students;
        this.sections = sections;
        this.userService = userService;
        this.audit = audit;
        this.users = users;
        this.mappings = mappings;
        this.participation = participation;
        this.notifications = notifications;
        this.auditLogs = auditLogs;
    }

    /**
     * Permanently deletes a student and their account. Their submitted feedback answers stay, but nothing links
     * them back to the student any more (identity mapping and participation record are removed).
     */
    @Transactional
    public void delete(Long actor, Long id, String confirm) {
        Student s = get(id);
        String usn = s.getUsn();
        if (confirm == null || !confirm.trim().equalsIgnoreCase(usn)) {
            throw new FieldValidationException("confirm", "Type the USN exactly to confirm");
        }
        deleteNow(actor, id);
    }

    /** Deletes the student and every link to them without asking for the USN (the admin screen already decided). */
    @Transactional
    public void deleteNow(Long actor, Long id) {
        Student s = get(id);
        String usn = s.getUsn();
        Long userId = s.getUser().getId();
        String username = s.getUser().getUsername();
        mappings.deleteByStudentId(s.getId());
        participation.deleteByStudentId(s.getId());
        notifications.deleteByUserId(userId);
        auditLogs.clearActor(userId);
        userService.forgetDevices(username);
        students.delete(s);
        students.flush();
        users.deleteById(userId);
        audit.log(actor, "STUDENT_DELETED", "STUDENT", String.valueOf(id), "usn=" + usn);
    }

    @Transactional(readOnly = true)
    public List<Student> search(Long departmentId, String query) {
        String q = "%" + (query == null ? "" : query.trim().toLowerCase(Locale.ROOT)) + "%";
        return departmentId == null ? students.searchAll(q) : students.searchByDepartment(departmentId, q);
    }

    @Transactional(readOnly = true)
    public Student get(Long id) {
        return students.findById(id).orElseThrow(() -> new NotFoundException("Student"));
    }

    @Transactional(readOnly = true)
    public Student forUser(Long userId) {
        return students.findByUser_Id(userId).orElse(null);
    }

    /** Creates the login account and the student record. The temporary password is returned once and never stored. */
    @Transactional
    public Created create(Long actor, StudentData d) {
        return create(actor, d, null);
    }

    /** Same as create, but with a chosen temporary password (the shared one for a whole import). Null means random. */
    @Transactional
    public Created create(Long actor, StudentData d, String chosenPassword) {
        String usn = checkUsn(d.usn());
        Section section = section(d.sectionId());
        if (!section.isActive()) {
            throw new FieldValidationException("sectionId", "This section is inactive");
        }
        String name = checkName(d.fullName());
        checkOptional(d);
        String temp = chosenPassword != null ? chosenPassword : TempPassword.generate();
        User user;
        try {
            user = userService.createUser(usn, temp, name, RoleName.STUDENT, UserStatus.ACTIVE, true,
                    blankToNull(d.mobile()), blankToNull(d.email()), null);
        } catch (IllegalArgumentException e) {
            throw new FieldValidationException("usn", "This USN already exists");
        }
        Student saved = students.save(new Student(user, name, section, d.admissionYear(),
                d.expectedGraduationDate(), blankToNull(d.mobile()), blankToNull(d.email())));
        audit.log(actor, "STUDENT_CREATED", "STUDENT", String.valueOf(saved.getId()), "usn=" + usn);
        return new Created(saved, temp);
    }

    @Transactional
    public void update(Long actor, Long id, StudentData d) {
        Student s = get(id);
        String usn = checkUsn(d.usn());
        Section section = section(d.sectionId());
        if (!section.isActive() && !section.getId().equals(s.getSection().getId())) {
            throw new FieldValidationException("sectionId", "This section is inactive");
        }
        String name = checkName(d.fullName());
        checkOptional(d);
        if (!usn.equals(s.getUser().getUsername())) {
            try {
                userService.renameUsername(s.getUser().getId(), usn);
            } catch (IllegalArgumentException e) {
                throw new FieldValidationException("usn", "This USN already exists");
            }
        }
        s.getUser().setDisplayName(name);
        s.getUser().setMobile(blankToNull(d.mobile()));
        s.getUser().setEmail(blankToNull(d.email()));
        s.update(name, section, d.admissionYear(), d.expectedGraduationDate(),
                blankToNull(d.mobile()), blankToNull(d.email()));
        audit.log(actor, "STUDENT_UPDATED", "STUDENT", String.valueOf(id), "usn=" + usn);
    }

    @Transactional
    public void setActive(Long actor, Long id, boolean active) {
        Student s = get(id);
        userService.setStatus(s.getUser().getId(), active ? UserStatus.ACTIVE : UserStatus.DISABLED);
        audit.log(actor, "STUDENT_STATUS_CHANGED", "STUDENT", String.valueOf(id), "active=" + active);
    }

    /** Admin-assisted reset: returns a new temporary password once. The old password is never visible. */
    @Transactional
    public String resetPassword(Long actor, Long id) {
        Student s = get(id);
        String temp = userService.resetPassword(s.getUser().getId());
        audit.log(actor, "STUDENT_PASSWORD_RESET", "STUDENT", String.valueOf(id), null);
        return temp;
    }

    /** Deactivates students whose expected graduation date has arrived. History is kept. */
    @Transactional
    public int deactivateGraduated(LocalDate today) {
        List<Student> due = students.findGraduated(today);
        for (Student s : due) {
            userService.setStatus(s.getUser().getId(), UserStatus.DISABLED);
            audit.log(null, "STUDENT_GRADUATED", "STUDENT", String.valueOf(s.getId()), "usn=" + s.getUser().getUsername());
        }
        return due.size();
    }

    // ---------- validation ----------

    private String checkUsn(String raw) {
        String usn = raw == null ? "" : raw.trim();
        if (!USN.matcher(usn).matches()) {
            throw new FieldValidationException("usn", "USN must be 3 to 32 letters, digits, dot, dash or underscore");
        }
        return usn.toLowerCase(Locale.ROOT);
    }

    private String checkName(String raw) {
        String n = raw == null ? "" : raw.trim();
        if (n.length() < 2 || n.length() > 120) {
            throw new FieldValidationException("fullName", "Name must be 2 to 120 characters");
        }
        return n;
    }

    private void checkOptional(StudentData d) {
        if (d.mobile() != null && !d.mobile().isBlank() && !MOBILE.matcher(d.mobile().trim()).matches()) {
            throw new FieldValidationException("mobile", "Enter a valid mobile number");
        }
        if (d.email() != null && !d.email().isBlank() && !EMAIL.matcher(d.email().trim()).matches()) {
            throw new FieldValidationException("email", "Enter a valid email address");
        }
        if (d.admissionYear() != null && (d.admissionYear() < 1990 || d.admissionYear() > 2100)) {
            throw new FieldValidationException("admissionYear", "Enter a valid year");
        }
    }

    private Section section(Long id) {
        if (id == null) {
            throw new FieldValidationException("sectionId", "Choose a section");
        }
        return sections.findById(id).orElseThrow(() -> new FieldValidationException("sectionId", "Choose a section"));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
