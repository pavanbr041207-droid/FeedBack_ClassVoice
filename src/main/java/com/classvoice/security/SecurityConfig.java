package com.classvoice.security;

import com.classvoice.repo.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.SecurityContextHolderFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder(@Value("${classvoice.bcrypt-strength:12}") int strength) {
        return new BCryptPasswordEncoder(strength);
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            LoginAttemptService attempts,
                                            RoleHomeSuccessHandler successHandler,
                                            UserRepository userRepository,
                                            ClassVoiceRememberMeServices rememberMeServices) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/setup", "/healthz", "/logo", "/css/**", "/js/**", "/error",
                        "/register/teacher", "/demo/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/s/*", "/s/*/qr.png").permitAll()
                .requestMatchers(HttpMethod.POST, "/s/*/review", "/s/*/submit").hasRole("STUDENT")
                .requestMatchers("/admin/admins/**", "/admin/investigations/**", "/admin/audit", "/admin/settings/**",
                        "/admin/appearance/**", "/admin/backup/**", "/admin/dev/**", "/admin/students/*/delete", "/admin/teachers/*/delete",
                        "/admin/students/*/delete-now", "/admin/teachers/*/delete-now", "/admin/bulk/**",
                        "/admin/demo/**")
                    .hasRole("MAIN_ADMIN")
                .requestMatchers("/admin/**").hasRole("COLLEGE_ADMIN")
                .requestMatchers("/teacher/**").hasRole("TEACHER")
                .requestMatchers("/student/**").hasRole("STUDENT")
                .anyRequest().authenticated())
            .formLogin(form -> form
                .loginPage("/login")
                .successHandler(successHandler)
                .failureUrl("/login?error")
                .permitAll())
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID", "SESSION"))
            .rememberMe(remember -> remember.key(RememberMeConfig.KEY).rememberMeServices(rememberMeServices))
            .sessionManagement(session -> session.sessionFixation(fix -> fix.migrateSession()))
            .headers(headers -> headers
                .contentSecurityPolicy(csp -> csp.policyDirectives(
                    "default-src 'self'; img-src 'self' data:; style-src 'self'; script-src 'self'; "
                        + "frame-ancestors 'none'; form-action 'self'; base-uri 'self'")))
            .addFilterBefore(new LoginRateLimitFilter(attempts), UsernamePasswordAuthenticationFilter.class)
            .addFilterAfter(new SessionTokenFilter(userRepository), SecurityContextHolderFilter.class)
            .addFilterAfter(new MustChangePasswordFilter(), SessionTokenFilter.class);
        return http.build();
    }
}
