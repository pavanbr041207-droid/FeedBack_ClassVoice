package com.classvoice.security;

import com.classvoice.repo.UserRepository;
import com.classvoice.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.rememberme.PersistentTokenBasedRememberMeServices;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;

/** Database-backed "remember me" (rotating tokens). An automatic sign-in also does the normal sign-in bookkeeping. */
public class ClassVoiceRememberMeServices extends PersistentTokenBasedRememberMeServices {

    private final SignInBookkeeping bookkeeping;
    private final UserRepository users;

    public ClassVoiceRememberMeServices(String key, UserDetailsService userDetailsService,
                                        PersistentTokenRepository tokenRepository,
                                        SignInBookkeeping bookkeeping, UserRepository users) {
        super(key, userDetailsService, tokenRepository);
        this.bookkeeping = bookkeeping;
        this.users = users;
    }

    @Override
    protected UserDetails processAutoLoginCookie(String[] cookieTokens, HttpServletRequest request,
                                                 HttpServletResponse response) {
        UserDetails details = super.processAutoLoginCookie(cookieTokens, request, response);
        users.findByUsername(UserService.normalize(details.getUsername()))
                .ifPresent(u -> bookkeeping.apply(request, u, RoleRoutes.homeFor(details.getAuthorities())));
        return details;
    }
}
