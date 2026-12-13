package com.classvoice.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;

/**
 * A separate security chain for the public /demo pages (S-15). It exists only on the demo deployment.
 * Anyone may open these pages, but: no HTTP session is created (so bots cannot fill the sessions table),
 * CSRF uses its own cookie, every response says noindex and no-referrer, and one address is rate limited.
 * Everything outside /demo keeps the normal chain from SecurityConfig.
 */
@Configuration
@ConditionalOnProperty(name = "classvoice.demo-site.enabled", havingValue = "true")
public class DemoSecurityConfig {

    @Bean
    @Order(1)
    SecurityFilterChain demoSecurityFilterChain(HttpSecurity http, DemoRateLimiter limiter,
            @Value("${server.servlet.session.cookie.secure:false}") boolean secureCookie) throws Exception {
        CookieCsrfTokenRepository csrfRepository = new CookieCsrfTokenRepository();
        csrfRepository.setCookieCustomizer(c -> c.path("/demo").sameSite("Lax").secure(secureCookie));
        http
            .securityMatcher("/demo/**")
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(csrf -> csrf.csrfTokenRepository(csrfRepository))
            .headers(headers -> headers
                .contentSecurityPolicy(csp -> csp.policyDirectives(
                    "default-src 'self'; img-src 'self' data:; style-src 'self'; script-src 'self'; "
                        + "frame-ancestors 'none'; form-action 'self'; base-uri 'self'"))
                .referrerPolicy(ref -> ref.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                .addHeaderWriter(new StaticHeadersWriter("X-Robots-Tag", "noindex, nofollow")))
            .addFilterBefore(new DemoRateLimitFilter(limiter), CsrfFilter.class);
        return http.build();
    }
}
