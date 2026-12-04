package com.classvoice.security;

import com.classvoice.domain.User;
import com.classvoice.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** What must happen after any successful sign-in, whether by password or by "remember me". */
@Component
public class SignInBookkeeping {

    private final UserService userService;

    public SignInBookkeeping(UserService userService) {
        this.userService = userService;
    }

    /** Records the one-device token for students and the forced-password-change flag. Returns true if a change is required. */
    public boolean apply(HttpServletRequest request, User user, String home) {
        HttpSession session = request.getSession();
        if ("/student/home".equals(home)) {
            String token = UUID.randomUUID().toString();
            userService.setActiveSessionToken(user.getUsername(), token);
            session.setAttribute(SessionTokenFilter.ATTR, token);
        }
        if (user.isMustChangePassword()) {
            session.setAttribute(MustChangePasswordFilter.ATTR, Boolean.TRUE);
            return true;
        }
        return false;
    }
}
