package com.classvoice.service;

import com.classvoice.domain.Department;
import com.classvoice.domain.RoleName;
import com.classvoice.domain.User;
import com.classvoice.domain.UserStatus;
import com.classvoice.repo.AuditLogRepository;
import com.classvoice.repo.DepartmentRepository;
import com.classvoice.repo.FeedbackSessionRepository;
import com.classvoice.repo.NotificationRepository;
import com.classvoice.repo.TeacherAssignmentRepository;
import com.classvoice.repo.UserRepository;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeacherService {

    public record Registration(String fullName, String mobile, Long departmentId, String username,
                               String password, String email) {

        public String getFullName() {
            return fullName;
        }

        public String getMobile() {
            return mobile;
        }

        public Long getDepartmentId() {
            return departmentId;
        }

        public String getUsername() {
            return username;
        }

        public String getPassword() {
            return password;
        }

        public String getEmail() {
            return email;
        }
    }

    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,32}");
    private static final Pattern MOBILE = Pattern.compile("[0-9+ -]{7,20}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private final UserRepository users;
    private final DepartmentRepository departments;
    private final UserService userService;
    private final NotificationService notifications;
    private final AuditService audit;
    private final EmailService email;
    private final FeedbackSessionRepository sessionRepo;
    private final TeacherAssignmentRepository assignmentRepo;
    private final NotificationRepository notificationRepo;
    private final AuditLogRepository auditLogs;

    public TeacherService(UserRepository users, DepartmentRepository departments, UserService userService,
                          NotificationService notifications, AuditService audit, EmailService email,
                          FeedbackSessionRepository sessionRepo, TeacherAssignmentRepository assignmentRepo,
                          NotificationRepository notificationRepo, AuditLogRepository auditLogs) {
        this.users = users;
        this.departments = departments;
        this.userService = userService;
        this.notifications = notifications;
        this.audit = audit;
        this.email = email;
        this.sessionRepo = sessionRepo;
        this.assignmentRepo = assignmentRepo;
        this.notificationRepo = notificationRepo;
        this.auditLogs = auditLogs;
    }

    /** Admin edits a teacher's details. Teachers cannot change these themselves. */
    @Transactional
    public void update(Long actor, Long id, String fullName, String mobile, String emailAddress, Long departmentId) {
        User t = get(id);
        String name = fullName == null ? "" : fullName.trim();
        if (name.length() < 2 || name.length() > 120) {
            throw new FieldValidationException("fullName", "Name must be 2 to 120 characters");
        }
        if (mobile == null || !MOBILE.matcher(mobile.trim()).matches()) {
            throw new FieldValidationException("mobile", "Enter a valid mobile number");
        }
        if (emailAddress != null && !emailAddress.isBlank() && !EMAIL.matcher(emailAddress.trim()).matches()) {
            throw new FieldValidationException("email", "Enter a valid email address");
        }
        Department dept = departmentId == null ? null : departments.findById(departmentId).orElse(null);
        if (dept == null) {
            throw new FieldValidationException("departmentId", "Choose a department");
        }
        if (!dept.isActive() && (t.getDepartment() == null || !t.getDepartment().getId().equals(dept.getId()))) {
            throw new FieldValidationException("departmentId", "This department is inactive");
        }
        t.setDisplayName(name);
        t.setMobile(mobile.trim());
        t.setEmail(emailAddress == null || emailAddress.isBlank() ? null : emailAddress.trim());
        t.setDepartment(dept);
        audit.log(actor, "TEACHER_UPDATED", "USER", String.valueOf(id), "username=" + t.getUsername());
    }

    /**
     * Permanently deletes a teacher who has no feedback sessions. A teacher with sessions must be deactivated
     * instead, so that past reports are never lost.
     */
    @Transactional
    public void delete(Long actor, Long id, String confirm) {
        User t = get(id);
        if (confirm == null || !confirm.trim().equalsIgnoreCase(t.getUsername())) {
            throw new FieldValidationException("confirm", "Type the username exactly to confirm");
        }
        deleteNow(actor, id);
    }

    /** True when the teacher owns feedback sessions (such a teacher can only be suspended, not deleted). */
    @Transactional(readOnly = true)
    public boolean hasSessions(Long id) {
        return sessionRepo.existsByTeacher_Id(id);
    }

    /** Deletes the teacher account without asking for the username. Still refused when feedback sessions exist. */
    @Transactional
    public void deleteNow(Long actor, Long id) {
        User t = get(id);
        if (sessionRepo.existsByTeacher_Id(id)) {
            throw new FieldValidationException("confirm",
                    "This teacher has feedback sessions, so deleting would erase past reports. Suspend the account instead.");
        }
        String username = t.getUsername();
        assignmentRepo.deleteForTeacher(id);
        notificationRepo.deleteByUserId(id);
        auditLogs.clearActor(id);
        userService.forgetDevices(username);
        users.deleteById(id);
        audit.log(actor, "TEACHER_DELETED", "USER", String.valueOf(id), "username=" + username);
    }

    @Transactional(readOnly = true)
    public List<User> all() {
        return users.findByRole_NameOrderByUsernameAsc(RoleName.TEACHER);
    }

    @Transactional(readOnly = true)
    public List<User> withStatus(UserStatus status) {
        return users.findByRole_NameAndStatusOrderByUsernameAsc(RoleName.TEACHER, status);
    }

    @Transactional(readOnly = true)
    public User get(Long id) {
        User u = users.findById(id).orElseThrow(() -> new NotFoundException("Teacher"));
        if (!RoleName.TEACHER.equals(u.getRole().getName())) {
            throw new NotFoundException("Teacher");
        }
        return u;
    }

    /**
     * Self-registration. The account cannot sign in until an admin approves it.
     * Not transactional on purpose: the account must be committed before the audit row (its own transaction) refers to it.
     */
    public User register(Registration r) {
        String name = r.fullName() == null ? "" : r.fullName().trim();
        if (name.length() < 2 || name.length() > 120) {
            throw new FieldValidationException("fullName", "Name must be 2 to 120 characters");
        }
        String username = r.username() == null ? "" : r.username().trim();
        if (!USERNAME.matcher(username).matches()) {
            throw new FieldValidationException("username", "3 to 32 letters, digits, dot, dash or underscore");
        }
        if (r.password() == null || r.password().length() < 10 || r.password().length() > 100) {
            throw new FieldValidationException("password", "Password must be 10 to 100 characters");
        }
        if (r.mobile() == null || !MOBILE.matcher(r.mobile().trim()).matches()) {
            throw new FieldValidationException("mobile", "Enter a valid mobile number");
        }
        if (r.email() != null && !r.email().isBlank() && !EMAIL.matcher(r.email().trim()).matches()) {
            throw new FieldValidationException("email", "Enter a valid email address");
        }
        Department dept = r.departmentId() == null ? null : departments.findById(r.departmentId()).orElse(null);
        if (dept == null || !dept.isActive()) {
            throw new FieldValidationException("departmentId", "Choose a department");
        }
        User user;
        try {
            user = userService.createUser(username, r.password(), name, RoleName.TEACHER, UserStatus.PENDING_APPROVAL,
                    false, r.mobile().trim(), r.email() == null || r.email().isBlank() ? null : r.email().trim(), dept);
        } catch (IllegalArgumentException e) {
            throw new FieldValidationException("username", "This username is taken");
        }
        audit.log(user.getId(), "TEACHER_REGISTERED", "USER", String.valueOf(user.getId()), "dept=" + dept.getCode());
        notifications.notifyAdmins("New teacher registration", name + " (" + dept.getCode() + ") is waiting for approval.",
                "/admin/teachers");
        return user;
    }

    @Transactional
    public void approve(Long actor, Long id) {
        transition(actor, id, UserStatus.PENDING_APPROVAL, UserStatus.ACTIVE, "TEACHER_APPROVED");
        User t = get(id);
        email.send(t.getEmail(), "Your ClassVoice account is approved",
                "Hello " + t.getDisplayName() + ",\n\nYour teacher account has been approved. You can now sign in with the username "
                        + "and password you chose at registration.\n\nClassVoice");
    }

    @Transactional
    public void reject(Long actor, Long id) {
        transition(actor, id, UserStatus.PENDING_APPROVAL, UserStatus.REJECTED, "TEACHER_REJECTED");
        User t = get(id);
        email.send(t.getEmail(), "Your ClassVoice registration",
                "Hello " + t.getDisplayName() + ",\n\nYour teacher registration was not approved. "
                        + "Please contact the college office if you think this is a mistake.\n\nClassVoice");
    }

    @Transactional
    public void suspend(Long actor, Long id) {
        transition(actor, id, UserStatus.ACTIVE, UserStatus.DISABLED, "TEACHER_SUSPENDED");
    }

    @Transactional
    public void reactivate(Long actor, Long id) {
        transition(actor, id, UserStatus.DISABLED, UserStatus.ACTIVE, "TEACHER_REACTIVATED");
    }

    @Transactional
    public String resetPassword(Long actor, Long id) {
        User t = get(id);
        String temp = userService.resetPassword(t.getId());
        audit.log(actor, "TEACHER_PASSWORD_RESET", "USER", String.valueOf(id), null);
        return temp;
    }

    private void transition(Long actor, Long id, UserStatus from, UserStatus to, String action) {
        User t = get(id);
        if (t.getStatus() != from) {
            throw new FieldValidationException("status", "This teacher is not in the expected state for that action");
        }
        userService.setStatus(t.getId(), to);
        audit.log(actor, action, "USER", String.valueOf(id), "username=" + t.getUsername().toLowerCase(Locale.ROOT));
    }
}
