package com.classvoice.demo;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

/** Answers 429 (friendly page) when one address sends too many demo requests. Not a Spring bean on purpose (see DemoSecurityConfig). */
public class DemoRateLimitFilter extends OncePerRequestFilter {

    private final DemoRateLimiter limiter;

    public DemoRateLimitFilter(DemoRateLimiter limiter) {
        this.limiter = limiter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (!limiter.allow(request.getRemoteAddr(), request.getMethod(), path)) {
            response.setStatus(429);
            response.setHeader("Retry-After", "60");
            // the forward is not filtered again (Spring Security filters REQUEST, ERROR and ASYNC dispatches only)
            request.getRequestDispatcher("/demo/error/429").forward(request, response);
            return;
        }
        chain.doFilter(request, response);
    }
}
