package com.classvoice.security;

import com.classvoice.repo.UserRepository;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.rememberme.JdbcTokenRepositoryImpl;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;

@Configuration
public class RememberMeConfig {

    /** Fresh on every start; the persistent tokens in the database do not depend on it. */
    public static final String KEY = UUID.randomUUID().toString();
    public static final int VALIDITY_SECONDS = 30 * 24 * 60 * 60;

    @Bean
    PersistentTokenRepository persistentTokenRepository(DataSource dataSource) {
        JdbcTokenRepositoryImpl repository = new JdbcTokenRepositoryImpl();
        repository.setDataSource(dataSource);
        return repository;
    }

    @Bean
    ClassVoiceRememberMeServices rememberMeServices(UserDetailsService userDetailsService,
                                                    PersistentTokenRepository tokens,
                                                    SignInBookkeeping bookkeeping,
                                                    UserRepository users,
                                                    @Value("${server.servlet.session.cookie.secure:false}") boolean secure) {
        ClassVoiceRememberMeServices services =
                new ClassVoiceRememberMeServices(KEY, userDetailsService, tokens, bookkeeping, users);
        services.setTokenValiditySeconds(VALIDITY_SECONDS);
        services.setUseSecureCookie(secure);
        return services;
    }
}
