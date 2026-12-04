package com.classvoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.classvoice.domain.RoleName;
import com.classvoice.repo.AuditLogRepository;
import com.classvoice.repo.UserRepository;
import com.classvoice.security.LoginAttemptService;
import com.classvoice.service.UserService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** S-12: with database sessions switched on, a sign-in is stored in the sessions table and works from the cookie alone. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "spring.autoconfigure.exclude=")
class JdbcSessionTest {

    private static final String PASSWORD = "Old-Password-1";

    @Autowired MockMvc mvc;
    @Autowired UserService userService;
    @Autowired UserRepository userRepo;
    @Autowired AuditLogRepository auditRepo;
    @Autowired LoginAttemptService attempts;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        jdbc.update("delete from spring_session");
        auditRepo.deleteAll();
        userRepo.deleteAll();
        attempts.reset();
        userService.createUser("teacher1", PASSWORD, "Teacher One", RoleName.TEACHER);
    }

    private Cookie signIn() throws Exception {
        MvcResult login = mvc.perform(post("/login").with(csrf())
                        .param("username", "teacher1").param("password", PASSWORD))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        Cookie cookie = login.getResponse().getCookie("SESSION");
        assertThat(cookie).as("the session cookie is named SESSION when sessions are in the database").isNotNull();
        return cookie;
    }

    @Test
    void signInIsStoredInTheDatabase() throws Exception {
        signIn();
        Integer rows = jdbc.queryForObject(
                "select count(*) from spring_session where principal_name = ?", Integer.class, "teacher1");
        assertThat(rows).isGreaterThanOrEqualTo(1);
        Integer contexts = jdbc.queryForObject(
                "select count(*) from spring_session_attributes where attribute_name = 'SPRING_SECURITY_CONTEXT'",
                Integer.class);
        assertThat(contexts).isGreaterThanOrEqualTo(1);
    }

    @Test
    void theCookieAloneRestoresTheSignIn() throws Exception {
        Cookie cookie = signIn();
        mvc.perform(get("/account/password").cookie(cookie)).andExpect(status().isOk());
    }

    @Test
    void withoutTheCookieYouAreSentToLogin() throws Exception {
        signIn();
        mvc.perform(get("/account/password")).andExpect(status().is3xxRedirection());
    }

    @Test
    void temporaryPasswordsAreNotWrittenToTheSessionsTable() throws Exception {
        signIn();
        Integer flash = jdbc.queryForObject(
                "select count(*) from spring_session_attributes where attribute_name like '%FLASH%'", Integer.class);
        assertThat(flash).isZero();
    }
}
