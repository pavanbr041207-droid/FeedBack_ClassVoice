package com.classvoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.classvoice.domain.*;
import com.classvoice.repo.*;
import com.classvoice.security.LoginAttemptService;
import com.classvoice.service.*;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "classvoice.demo.enabled=true")
class DemoDataTest {


    @Autowired org.springframework.test.web.servlet.MockMvc mvc;
    @Autowired TestDb db;
    @Autowired UserRepository userRepo;
    @Autowired StudentRepository studentRepo;
    @Autowired TeacherAssignmentRepository assignRepo;
    @Autowired FeedbackSessionRepository sessionRepo;
    @Autowired LoginAttemptService attempts;

    private RequestPostProcessor main() {
        return user("admin1").roles("COLLEGE_ADMIN", "MAIN_ADMIN");
    }

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        db.clean();
        attempts.reset();
    }

    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        db.clean();
    }

    @Test
    void loadingDemoDataCreatesAReadyCollegeWithKnownLogins() throws Exception {
        mvc.perform(post("/admin/dev/demo-data").with(csrf()).with(main())).andExpect(status().isOk())
                .andExpect(content().string(containsString("demo.teacher")))
                .andExpect(content().string(containsString("DemoTeacher#2026")))
                .andExpect(content().string(containsString("demo.student")));
        assertThat(userRepo.findByUsername("demo.teacher")).isPresent();
        assertThat(studentRepo.count()).isEqualTo(2);
        assertThat(assignRepo.count()).isEqualTo(1);
        assertThat(sessionRepo.count()).isEqualTo(1);
        mvc.perform(post("/login").with(csrf()).param("username", "demo.teacher").param("password", "DemoTeacher#2026"))
                .andExpect(redirectedUrl("/teacher/home"));
        mvc.perform(post("/login").with(csrf()).param("username", "demo.student").param("password", "DemoStudent#2026"))
                .andExpect(redirectedUrl("/student/home"));
    }

    @Test
    void loadingTwiceDoesNotDuplicateAnything() throws Exception {
        mvc.perform(post("/admin/dev/demo-data").with(csrf()).with(main())).andExpect(status().isOk());
        mvc.perform(post("/admin/dev/demo-data").with(csrf()).with(main())).andExpect(status().isOk())
                .andExpect(content().string(containsString("already loaded")));
        assertThat(studentRepo.count()).isEqualTo(2);
        assertThat(sessionRepo.count()).isEqualTo(1);
    }

    @Test
    void onlyTheMainAdminSeesTheDemoPageAndTile() throws Exception {
        mvc.perform(get("/admin/dev/demo-data").with(user("limited1").roles("COLLEGE_ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/dev/demo-data").with(user("t").roles("TEACHER"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/home").with(main())).andExpect(content().string(containsString("Demo data (local only)")));
        mvc.perform(get("/admin/home").with(user("limited1").roles("COLLEGE_ADMIN")))
                .andExpect(content().string(not(containsString("Demo data (local only)"))));
    }
}
