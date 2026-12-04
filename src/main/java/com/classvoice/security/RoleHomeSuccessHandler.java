package com.classvoice.security;

import com.classvoice.domain.User;
import com.classvoice.repo.UserRepository;
import com.classvoice.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

@Component
public class RoleHomeSuccessHandler implements AuthenticationSuccessHandler {

    public static final String NEXT_ATTR = "cv.next";

    private final UserRepository users;
    private final SignInBookkeeping bookkeeping;

    public RoleHomeSuccessHandler(UserRepository users, SignInBookkeeping bookkeeping) {
        this.users = users;
        this.bookkeeping = bookkeeping;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        HttpSession session = request.getSession();
        String ctx = request.getContextPath();
        String home = RoleRoutes.homeFor(authentication.getAuthorities());
        User user = users.findByUsername(UserService.normalize(authentication.getName())).orElse(null);
        if (user != null && bookkeeping.apply(request, user, home)) {
            response.sendRedirect(ctx + "/account/password?required");
            return;
        }
        Object next = session.getAttribute(NEXT_ATTR);
        if (next instanceof String path && path.startsWith("/s/") && "/student/home".equals(home)) {
            session.removeAttribute(NEXT_ATTR);
            response.sendRedirect(ctx + path);
            return;
        }
        response.sendRedirect(ctx + home);
    }
}
