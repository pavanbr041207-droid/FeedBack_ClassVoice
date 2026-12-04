package com.classvoice.security;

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

/** After a temporary password, the user may only change the password (or sign out) until they have done so. */
public class MustChangePasswordFilter extends OncePerRequestFilter {

    public static final String ATTR = "cv.mustChange";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            HttpSession session = request.getSession(false);
            if (session != null && Boolean.TRUE.equals(session.getAttribute(ATTR))) {
                String path = request.getRequestURI().substring(request.getContextPath().length());
                boolean allowed = path.startsWith("/account/password") || path.equals("/logout")
                        || path.startsWith("/css/") || path.startsWith("/js/") || path.equals("/error")
                        || path.equals("/logo");
                if (!allowed) {
                    response.sendRedirect(request.getContextPath() + "/account/password?required");
                    return;
                }
            }
        }
        chain.doFilter(request, response);
    }
}
