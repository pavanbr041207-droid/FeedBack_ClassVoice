package com.classvoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.classvoice.domain.*;
import com.classvoice.repo.*;
import com.classvoice.service.*;
import com.classvoice.web.Credential;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RememberMeTest extends FlowTestBase {

    private Cookie rememberedLogin(String username) throws Exception {
        MvcResult r = mvc.perform(post("/login").with(csrf()).param("username", username).param("password", PW)
                .param("remember-me", "on")).andReturn();
        Cookie c = r.getResponse().getCookie("remember-me");
        assertThat(c).isNotNull();
        assertThat(c.getMaxAge()).isGreaterThan(24 * 60 * 60);
        return c;
    }

    @Test
    void tickingTheBoxKeepsYouSignedInWithoutASession() throws Exception {
        Cookie c = rememberedLogin("teacher1");
        mvc.perform(get("/teacher/home").cookie(c)).andExpect(status().isOk());
        mvc.perform(get("/teacher/home")).andExpect(status().is3xxRedirection());
    }

    @Test
    void withoutTheBoxNoCookieIsSet() throws Exception {
        MvcResult r = mvc.perform(post("/login").with(csrf()).param("username", "teacher1").param("password", PW))
                .andExpect(redirectedUrl("/teacher/home")).andReturn();
        assertThat(r.getResponse().getCookie("remember-me")).isNull();
    }

    @Test
    void aPasswordResetEndsEveryRememberedDevice() throws Exception {
        Cookie c = rememberedLogin("teacher1");
        userService.resetPassword(teacher1.getId());
        mvc.perform(get("/teacher/home").cookie(c)).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void aPasswordChangeEndsEveryRememberedDevice() throws Exception {
        MvcResult login = mvc.perform(post("/login").with(csrf()).param("username", "teacher1").param("password", PW)
                .param("remember-me", "on")).andReturn();
        Cookie c = login.getResponse().getCookie("remember-me");
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession();
        mvc.perform(post("/account/password").session(session).with(csrf()).param("currentPassword", PW)
                .param("newPassword", "Another-Pass-77").param("confirmPassword", "Another-Pass-77"))
                .andExpect(redirectedUrl("/login?pwchanged"));
        mvc.perform(get("/teacher/home").cookie(c)).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void aSuspendedAccountCannotUseItsRememberedDevice() throws Exception {
        Cookie c = rememberedLogin("teacher1");
        userService.setStatus(teacher1.getId(), UserStatus.DISABLED);
        mvc.perform(get("/teacher/home").cookie(c)).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void signingOutForgetsTheDevice() throws Exception {
        MvcResult login = mvc.perform(post("/login").with(csrf()).param("username", "teacher1").param("password", PW)
                .param("remember-me", "on")).andReturn();
        Cookie c = login.getResponse().getCookie("remember-me");
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession();
        mvc.perform(post("/logout").session(session).cookie(c).with(csrf())).andExpect(status().is3xxRedirection());
        mvc.perform(get("/teacher/home").cookie(c)).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void aRememberedStudentStillHasOnlyOneActiveDevice() throws Exception {
        student("stu1", secA);
        MvcResult login = mvc.perform(post("/login").with(csrf()).param("username", "stu1").param("password", PW)
                .param("remember-me", "on")).andExpect(redirectedUrl("/student/home")).andReturn();
        Cookie c = login.getResponse().getCookie("remember-me");
        MockHttpSession firstDevice = (MockHttpSession) login.getRequest().getSession();
        mvc.perform(get("/student/home").session(firstDevice)).andExpect(status().isOk());
        // a second device comes in through the remembered cookie, with no session of its own
        mvc.perform(get("/student/home").cookie(c)).andExpect(status().isOk());
        mvc.perform(get("/student/home").session(firstDevice)).andExpect(redirectedUrl("/login?replaced"));
    }

    @Test
    void loginPageOffersTheCheckbox() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk())
                .andExpect(content().string(containsString("remember-me")))
                .andExpect(content().string(containsString("30 days")));
    }
}
