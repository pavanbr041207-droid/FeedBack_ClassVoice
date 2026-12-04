package com.classvoice.service;

import com.classvoice.domain.AdminLevel;
import com.classvoice.domain.RoleName;
import com.classvoice.domain.User;
import com.classvoice.domain.UserStatus;
import com.classvoice.repo.UserRepository;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Main admins create and manage limited admins. Main admins themselves cannot be disabled from the screens. */
@Service
public class AdminAccountService {

    public record Created(User admin, String temporaryPassword) {
        public User getAdmin() {
            return admin;
        }

        public String getTemporaryPassword() {
            return temporaryPassword;
        }
    }

    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,32}");

    private final UserRepository users;
    private final UserService userService;
    private final AuditService audit;

    public AdminAccountService(UserRepository users, UserService userService, AuditService audit) {
        this.users = users;
        this.userService = userService;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<User> all() {
        return users.findByRole_NameOrderByUsernameAsc(RoleName.COLLEGE_ADMIN);
    }

    /** Not transactional on purpose: the account must be committed before the audit row refers to it. */
    public Created createLimited(Long actor, String username, String displayName) {
        String name = displayName == null ? "" : displayName.trim();
        if (name.length() < 2 || name.length() > 120) {
            throw new FieldValidationException("displayName", "Name must be 2 to 120 characters");
        }
        String u = username == null ? "" : username.trim();
        if (!USERNAME.matcher(u).matches()) {
            throw new FieldValidationException("username", "3 to 32 letters, digits, dot, dash or underscore");
        }
        String temp = TempPassword.generate();
        User admin;
        try {
            admin = userService.createAdmin(u, temp, name, AdminLevel.LIMITED, true);
        } catch (IllegalArgumentException e) {
            throw new FieldValidationException("username", "This username is taken");
        }
        audit.log(actor, "ADMIN_CREATED", "USER", String.valueOf(admin.getId()), "level=LIMITED;username=" + admin.getUsername());
        return new Created(admin, temp);
    }

    @Transactional
    public void setActive(Long actor, Long id, boolean active) {
        User target = limited(id, actor);
        userService.setStatus(target.getId(), active ? UserStatus.ACTIVE : UserStatus.DISABLED);
        audit.log(actor, "ADMIN_STATUS_CHANGED", "USER", String.valueOf(id), "active=" + active);
    }

    @Transactional
    public String resetPassword(Long actor, Long id) {
        User target = limited(id, actor);
        String temp = userService.resetPassword(target.getId());
        audit.log(actor, "ADMIN_PASSWORD_RESET", "USER", String.valueOf(id), null);
        return temp;
    }

    private User limited(Long id, Long actor) {
        User target = users.findById(id).orElseThrow(() -> new NotFoundException("Admin"));
        if (!RoleName.COLLEGE_ADMIN.equals(target.getRole().getName())) {
            throw new NotFoundException("Admin");
        }
        if (target.isMainAdmin()) {
            throw new FieldValidationException("admin", "A main admin cannot be changed here");
        }
        if (target.getId().equals(actor)) {
            throw new FieldValidationException("admin", "You cannot change your own account here");
        }
        return target;
    }
}
