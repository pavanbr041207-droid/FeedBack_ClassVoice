package com.classvoice.security;

import com.classvoice.domain.User;
import com.classvoice.repo.UserRepository;
import com.classvoice.service.UserService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * One active session per student, enforced on the server. A new login stores a new token in the database;
 * any older session still holding the previous token is signed out on its next request.
 */
public class SessionTokenFilter extends OncePerRequestFilter {

    public static final String ATTR = "cv.token";

    private final UserRepository users;

    public SessionTokenFilter(UserRepository users) {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)
                && auth.getAuthorities().stream().anyMatch(a -> "ROLE_STUDENT".equals(a.getAuthority()))) {
            HttpSession session = request.getSession(false);
            Object token = session == null ? null : session.getAttribute(ATTR);
            if (token != null) {
                String current = users.findByUsername(UserService.normalize(auth.getName()))
                        .map(User::getActiveSessionToken).orElse(null);
                if (!token.equals(current)) {
                    session.invalidate();
                    SecurityContextHolder.clearContext();
                    response.sendRedirect(request.getContextPath() + "/login?replaced");
                    return;
                }
            }
        }
        chain.doFilter(request, response);
    }
}
