package com.classvoice.service;

import com.classvoice.domain.Department;
import com.classvoice.domain.Role;
import com.classvoice.domain.RoleName;
import com.classvoice.domain.User;
import com.classvoice.domain.UserStatus;
import com.classvoice.repo.RoleRepository;
import com.classvoice.repo.UserRepository;
import java.time.Instant;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;
    private final PersistentTokenRepository rememberTokens;

    public UserService(UserRepository users, RoleRepository roles, PasswordEncoder encoder,
                       PersistentTokenRepository rememberTokens) {
        this.users = users;
        this.roles = roles;
        this.encoder = encoder;
        this.rememberTokens = rememberTokens;
    }

    /** Signs the user out of every "remember me" device. */
    public void forgetDevices(String username) {
        rememberTokens.removeUserTokens(normalize(username));
    }

    @Transactional
    public User createAdmin(String username, String rawPassword, String displayName, String level, boolean mustChange) {
        User admin = createUser(username, rawPassword, displayName, RoleName.COLLEGE_ADMIN, UserStatus.ACTIVE,
                mustChange, null, null, null);
        admin.setAdminLevel(level);
        return admin;
    }

    public static String normalize(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }

    @Transactional
    public User createUser(String username, String rawPassword, String displayName, String roleName) {
        return createUser(username, rawPassword, displayName, roleName, UserStatus.ACTIVE, false, null, null, null);
    }

    @Transactional
    public User createUser(String username, String rawPassword, String displayName, String roleName,
                           UserStatus status, boolean mustChangePassword, String mobile, String email,
                           Department department) {
        String normalized = normalize(username);
        if (users.findByUsername(normalized).isPresent()) {
            throw new IllegalArgumentException("Username already exists");
        }
        Role role = roles.findByName(roleName)
                .orElseThrow(() -> new IllegalStateException("Unknown role: " + roleName));
        User user = new User(normalized, encoder.encode(rawPassword), role, status, displayName);
        user.setMustChangePassword(mustChangePassword);
        user.setMobile(mobile);
        user.setEmail(email);
        user.setDepartment(department);
        return users.save(user);
    }

    /** Sets a new random temporary password, forces a change at next login, ends any active session. Returns it once. */
    @Transactional
    public String resetPassword(Long userId) {
        return resetPassword(userId, null);
    }

    /** Same as above, but with a chosen temporary password (a shared one for a class). Null means random. */
    @Transactional
    public String resetPassword(Long userId, String chosen) {
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("User"));
        String temp = chosen != null ? chosen : TempPassword.generate();
        user.setPasswordHash(encoder.encode(temp));
        user.setMustChangePassword(true);
        user.setActiveSessionToken(null);
        forgetDevices(user.getUsername());
        return temp;
    }

    @Transactional
    public void setStatus(Long userId, UserStatus status) {
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("User"));
        user.setStatus(status);
        user.setActiveSessionToken(null);
        forgetDevices(user.getUsername());
    }

    @Transactional
    public void renameUsername(Long userId, String newUsername) {
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("User"));
        String normalized = normalize(newUsername);
        users.findByUsername(normalized).filter(other -> !other.getId().equals(userId)).ifPresent(other -> {
            throw new IllegalArgumentException("Username already exists");
        });
        forgetDevices(user.getUsername());
        user.setUsername(normalized);
    }

    /** Stores the token that identifies the one allowed active session of this user. */
    @Transactional
    public void setActiveSessionToken(String username, String token) {
        users.findByUsername(normalize(username)).ifPresent(u -> u.setActiveSessionToken(token));
    }

    @Transactional
    public void recordLogin(String username) {
        users.findByUsername(normalize(username)).ifPresent(u -> u.setLastLoginAt(Instant.now()));
    }

    /** Verifies the current password, rejects reuse, stores the new BCrypt hash. Caller audits after commit. Never logs passwords. */
    @Transactional
    public PasswordChangeResult changePassword(String username, String currentPassword, String newPassword) {
        User user = users.findByUsername(normalize(username)).orElse(null);
        if (user == null || !encoder.matches(currentPassword, user.getPasswordHash())) {
            return PasswordChangeResult.WRONG_CURRENT;
        }
        if (encoder.matches(newPassword, user.getPasswordHash())) {
            return PasswordChangeResult.SAME_AS_CURRENT;
        }
        user.setPasswordHash(encoder.encode(newPassword));
        user.setMustChangePassword(false);
        user.setActiveSessionToken(null);
        forgetDevices(user.getUsername());
        return PasswordChangeResult.OK;
    }
}
